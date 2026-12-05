package com.printium.consign.data

import androidx.room.*
import com.printium.consign.domain.StandStock
import com.printium.consign.domain.LocationOption
import kotlinx.coroutines.flow.Flow
import com.printium.consign.domain.CatalogItem
import com.printium.consign.domain.LocationQuantity

@Dao
internal interface CoreDao {
    @Query("""SELECT sl.productId,sl.skuSnapshot,sl.nameSnapshot,v.standId,s.merchantId,v.id AS visitId,v.periodStart,v.periodEnd,sl.qty,sl.netCents
        FROM sale_lines sl JOIN settlements a ON sl.settlementId=a.id JOIN visits v ON a.visitId=v.id JOIN stands s ON v.standId=s.id JOIN products p ON sl.productId=p.id
        WHERE a.status='CLOSED' AND v.status='CLOSED' AND v.periodEnd BETWEEN :start AND :end
        AND (:merchant='' OR s.merchantId=:merchant) AND (:stand='' OR s.id=:stand) AND (:category='' OR p.category=:category)
        AND (p.skuNormalized LIKE :pattern ESCAPE '\' OR p.name LIKE :pattern ESCAPE '\') ORDER BY sl.productId,v.periodEnd,v.id LIMIT 10001""")
    suspend fun planningSales(start:String,end:String,merchant:String,stand:String,category:String,pattern:String):List<com.printium.consign.domain.PlanningSale>
    @Query("""SELECT c.productId,v.standId,v.id AS visitId,v.periodStart,v.periodEnd,c.expectedQty,c.countedQty,c.soldQty,COALESCE(sl.qty,0) AS confirmedSold,
        CASE WHEN a.status='CLOSED' AND v.status='CLOSED' AND a.periodStart=v.periodStart AND a.periodEnd=v.periodEnd AND c.unresolvedQty=0 THEN 1 ELSE 0 END AS validStatus
        FROM count_lines c JOIN visits v ON c.visitId=v.id JOIN stands s ON v.standId=s.id JOIN products p ON p.id=c.productId
        LEFT JOIN settlements a ON a.visitId=v.id LEFT JOIN sale_lines sl ON sl.settlementId=a.id AND sl.productId=c.productId
        WHERE (a.status='CLOSED' OR v.status='CLOSED') AND v.periodStart>=:start AND v.periodEnd<=:end
        AND (:merchant='' OR s.merchantId=:merchant) AND (:stand='' OR s.id=:stand) AND (:category='' OR p.category=:category)
        AND (p.skuNormalized LIKE :pattern ESCAPE '\' OR p.name LIKE :pattern ESCAPE '\') ORDER BY c.productId,v.standId,v.periodStart,v.id LIMIT 10001""")
    suspend fun planningExposure(start:String,end:String,merchant:String,stand:String,category:String,pattern:String):List<com.printium.consign.domain.ExposureRow>
    @Query("""SELECT p.id,p.skuNormalized AS sku,p.name,p.category,p.active,p.catalogRevision AS revision,p.reorderPointQty AS threshold,
        COALESCE(c.qty,0) AS centralQty,COALESCE(b.qty,0) AS standQty,p.costCents
        FROM products p LEFT JOIN stock_balances c ON c.productId=p.id AND c.locationId=:central
        LEFT JOIN stock_balances b ON b.productId=p.id AND b.locationId=:location
        WHERE (:category='' OR p.category=:category) AND (p.skuNormalized LIKE :pattern ESCAPE '\' OR p.name LIKE :pattern ESCAPE '\')
        ORDER BY p.skuNormalized,p.id LIMIT 10001""")
    suspend fun planningProducts(central:String,location:String,category:String,pattern:String):List<com.printium.consign.domain.PlanningProduct>
    @Query("""SELECT b.productId,SUM(b.qty) AS qty FROM stock_balances b JOIN locations l ON l.id=b.locationId WHERE l.type='STAND' GROUP BY b.productId ORDER BY b.productId LIMIT 10001""")
    suspend fun planningDistribution():List<com.printium.consign.domain.DistributedStock>
    @Query("""SELECT p.id,p.skuNormalized AS sku,p.name,p.category,p.active,p.catalogRevision AS revision,p.reorderPointQty AS threshold,
        COALESCE(c.qty,0) AS centralQty,COALESCE(b.qty,0) AS standQty,p.costCents
        FROM products p LEFT JOIN stock_balances c ON c.productId=p.id AND c.locationId=:central
        LEFT JOIN stock_balances b ON b.productId=p.id AND b.locationId=:location WHERE p.id=:id""")
    suspend fun planningProduct(id:String,central:String,location:String):com.printium.consign.domain.PlanningProduct?
    @Query("""SELECT s.id,s.normalizedCode || ' — ' || m.name AS label,s.merchantId,s.capacity,
        EXISTS(SELECT 1 FROM visits v WHERE v.standId=s.id AND v.status='OPEN') AS open
        FROM stands s JOIN merchants m ON s.merchantId=m.id WHERE s.active=1 AND m.active=1 ORDER BY m.name COLLATE NOCASE,s.normalizedCode,s.id LIMIT 50 OFFSET :offset""")
    suspend fun planningStands(offset:Long):List<com.printium.consign.domain.PlanningStandOption>
    @Query("SELECT COUNT(*) FROM stock_balances WHERE locationId=:id AND qty>0") suspend fun planningBalanceCount(id:String):Int
    @Query("SELECT id,action,timestamp,reason,resultRef FROM audit_events WHERE action IN ('PLAN_REPLENISH','PLAN_ROTATION','PLAN_PRODUCTION') ORDER BY timestamp DESC,id DESC LIMIT 50 OFFSET :offset")
    suspend fun planningHistory(offset:Long):List<com.printium.consign.domain.PlanHistory>
    @Query("""SELECT m.id,m.productId,p.skuNormalized AS sku,p.name,m.fromLocationId,m.toLocationId,m.qty,m.type,m.referenceId
        FROM stock_movements m JOIN products p ON m.productId=p.id WHERE m.referenceId=:ref AND EXISTS(SELECT 1 FROM audit_events a WHERE a.resultRef=:ref AND a.action IN ('PLAN_REPLENISH','PLAN_ROTATION','PLAN_PRODUCTION'))
        ORDER BY m.eventId,m.id LIMIT 101""")
    suspend fun planningMovements(ref:String):List<com.printium.consign.domain.PlanMovement>
    @Query("""SELECT a.id,s.merchantId,s.id AS standId,a.periodStart,a.periodEnd,a.status,v.status AS visitStatus,a.commissionBps,a.grossCents,a.adjustmentCents,a.taxCents,a.commissionCents,a.printiumDueCents,a.merchantNameSnapshot,a.standCodeSnapshot
        FROM settlements a JOIN visits v ON v.id=a.visitId JOIN stands s ON s.id=v.standId
        WHERE a.periodEnd BETWEEN :start AND :end AND (:merchant='' OR s.merchantId=:merchant) AND (:stand='' OR s.id=:stand)
        ORDER BY a.periodEnd,a.id LIMIT 10001""")
    suspend fun reportSettlements(start:String,end:String,merchant:String,stand:String):List<com.printium.consign.domain.ReportSettlement>
    @Query("""SELECT l.settlementId,l.productId,l.skuSnapshot,l.nameSnapshot,l.qty,l.priceCents,l.costCents,l.discountCents,l.netCents,p.category
        FROM sale_lines l JOIN settlements a ON l.settlementId=a.id JOIN visits v ON a.visitId=v.id JOIN stands s ON v.standId=s.id JOIN products p ON p.id=l.productId
        WHERE a.periodEnd BETWEEN :start AND :end AND (:merchant='' OR s.merchantId=:merchant) AND (:stand='' OR s.id=:stand)
        ORDER BY a.periodEnd,l.settlementId,l.productId LIMIT 10001""")
    suspend fun reportSales(start:String,end:String,merchant:String,stand:String):List<com.printium.consign.domain.ReportSale>
    @Query("""SELECT p.id,p.settlementId,p.amountCents,p.method,p.paidAt,p.reversalOf FROM payments p JOIN settlements a ON p.settlementId=a.id JOIN visits v ON a.visitId=v.id JOIN stands s ON v.standId=s.id
        WHERE a.periodEnd BETWEEN :start AND :end AND (:merchant='' OR s.merchantId=:merchant) AND (:stand='' OR s.id=:stand)
        ORDER BY p.paidAt,p.id LIMIT 10001""")
    suspend fun reportCohortPayments(start:String,end:String,merchant:String,stand:String):List<com.printium.consign.domain.ReportPayment>
    @Query("""SELECT p.id,p.settlementId,p.amountCents,p.method,p.paidAt,p.reversalOf FROM payments p JOIN settlements a ON p.settlementId=a.id JOIN visits v ON a.visitId=v.id JOIN stands s ON v.standId=s.id
        WHERE p.paidAt>=:start AND p.paidAt<:end AND (:merchant='' OR s.merchantId=:merchant) AND (:stand='' OR s.id=:stand) ORDER BY p.paidAt,p.id LIMIT 10001""")
    suspend fun reportCash(start:Long,end:Long,merchant:String,stand:String):List<com.printium.consign.domain.ReportPayment>
    @Query("""SELECT l.id AS locationId,'Central' AS label,p.id AS productId,p.skuNormalized AS sku,p.name,p.category,p.active,COALESCE(b.qty,0) qty,1 AS central,p.reorderPointQty AS threshold
        FROM products p JOIN locations l ON l.type='CENTRAL' LEFT JOIN stock_balances b ON b.productId=p.id AND b.locationId=l.id WHERE (:category='' OR p.category=:category)
        UNION ALL SELECT l.id,s.normalizedCode,p.id,p.skuNormalized,p.name,p.category,p.active,b.qty,0,NULL
        FROM stock_balances b JOIN products p ON p.id=b.productId JOIN locations l ON l.id=b.locationId JOIN stands s ON s.id=l.standId
        WHERE (:category='' OR p.category=:category) AND (:merchant='' OR s.merchantId=:merchant) AND (:stand='' OR s.id=:stand)
        ORDER BY central DESC,locationId,productId LIMIT 10001""")
    suspend fun reportInventory(category:String,merchant:String,stand:String):List<com.printium.consign.domain.InventoryReportRow>
    @Query("""SELECT s.id,s.normalizedCode AS label,s.merchantId,s.capacity,COALESCE((SELECT SUM(b.qty) FROM stock_balances b JOIN locations l ON b.locationId=l.id WHERE l.standId=s.id),0) AS occupied,s.active,
        (SELECT COUNT(*) FROM visits v WHERE v.standId=s.id AND v.status='OPEN') AS openVisits
        FROM stands s WHERE (:merchant='' OR s.merchantId=:merchant) AND (:stand='' OR s.id=:stand) ORDER BY s.id LIMIT 10001""")
    suspend fun reportStands(merchant:String,stand:String):List<com.printium.consign.domain.StandReport>
    @Query("SELECT COUNT(*) FROM merchants WHERE active=1 AND (:merchant='' OR id=:merchant)") suspend fun reportMerchantCount(merchant:String):Int
    @Query("""SELECT m.id,p.skuNormalized AS sku,m.type,m.qty,m.occurredAt,m.referenceId,m.fromLocationId AS source,m.toLocationId AS destination
        FROM stock_movements m JOIN products p ON p.id=m.productId LEFT JOIN locations a ON a.id=m.fromLocationId LEFT JOIN stands sa ON sa.id=a.standId
        LEFT JOIN locations b ON b.id=m.toLocationId LEFT JOIN stands sb ON sb.id=b.standId
        WHERE m.occurredAt>=:start AND m.occurredAt<:end AND (:category='' OR p.category=:category)
        AND (:merchant='' OR sa.merchantId=:merchant OR sb.merchantId=:merchant) AND (:stand='' OR sa.id=:stand OR sb.id=:stand)
        ORDER BY m.occurredAt,m.id LIMIT 10001""")
    suspend fun reportMovements(start:Long,end:Long,merchant:String,stand:String,category:String):List<com.printium.consign.domain.ReportMovement>
    @Insert suspend fun insertProduct(value: Product)
    @Update suspend fun updateProduct(value: Product)
    @Query("SELECT * FROM products WHERE id=:id") suspend fun product(id: String): Product?
    @Query("SELECT * FROM products WHERE skuNormalized=:sku") suspend fun productBySku(sku: String): Product?
    @Insert suspend fun insertPhoto(value: Photo)
    @Query("SELECT * FROM photos WHERE id=:id") suspend fun photo(id: String): Photo?
    @Query("SELECT * FROM photos WHERE relativePath=:path") suspend fun photoByPath(path: String): Photo?
    @Query("SELECT COUNT(*) FROM products WHERE photoId=:id") suspend fun photoReferences(id: String): Int
    @Query("DELETE FROM photos WHERE id=:id AND NOT EXISTS(SELECT 1 FROM products WHERE photoId=:id)") suspend fun deleteUnusedPhoto(id: String)
    @Query("SELECT relativePath FROM photos") suspend fun photoPaths(): List<String>
    @Query("SELECT COUNT(*) FROM count_lines c JOIN visits v ON c.visitId=v.id WHERE c.productId=:id AND v.status='OPEN'") suspend fun openProductVisits(id: String): Int
    @Query("""SELECT p.id,p.skuNormalized,p.name,p.category,p.variant,p.priceCents,p.costCents,p.active,p.reorderPointQty,p.catalogRevision,
        COALESCE(b.qty,0) AS centralQty FROM products p LEFT JOIN stock_balances b ON b.productId=p.id AND b.locationId=:central
        WHERE (p.skuNormalized LIKE :pattern ESCAPE '\' OR p.name LIKE :pattern ESCAPE '\' OR p.category LIKE :pattern ESCAPE '\' OR p.variant LIKE :pattern ESCAPE '\')
        AND (:category='' OR p.category=:category)
        AND (:status='ALL' OR (:status='ACTIVE' AND p.active=1) OR (:status='INACTIVE' AND p.active=0)
        OR (:status='LOW' AND p.active=1 AND (COALESCE(b.qty,0)=0 OR (p.reorderPointQty IS NOT NULL AND COALESCE(b.qty,0)<=p.reorderPointQty)))
        OR (:status='ZERO' AND p.active=1 AND COALESCE(b.qty,0)=0))
        ORDER BY CASE WHEN :sort='NAME' THEN p.name END COLLATE NOCASE,
        CASE WHEN :sort='SKU' THEN p.skuNormalized END,CASE WHEN :sort='STOCK' THEN COALESCE(b.qty,0) END,p.id
        LIMIT :limit OFFSET :offset""")
    fun observeCatalog(central:String,pattern:String,category:String,status:String,sort:String,limit:Int,offset:Long): Flow<List<CatalogItem>>
    @Query("SELECT * FROM products WHERE id=:id") fun observeProduct(id:String): Flow<Product?>
    @Query("""SELECT l.id AS locationId, CASE WHEN l.type='CENTRAL' THEN 'Central' ELSE COALESCE(s.normalizedCode,l.id) END AS label, b.qty
        FROM stock_balances b JOIN locations l ON b.locationId=l.id LEFT JOIN stands s ON l.standId=s.id
        WHERE b.productId=:id ORDER BY l.type,l.id""")
    fun observeLocationQuantities(id:String): Flow<List<LocationQuantity>>
    @Query("""SELECT * FROM stock_movements WHERE productId=:id AND (:location='' OR fromLocationId=:location OR toLocationId=:location)
        AND (:type='' OR type=:type) AND occurredAt BETWEEN :start AND :end ORDER BY occurredAt DESC,id DESC LIMIT :limit OFFSET :offset""")
    fun observeLedger(id:String,location:String,type:String,start:Long,end:Long,limit:Int,offset:Long): Flow<List<StockMovement>>
    @Query("""SELECT * FROM merchants WHERE (:status='ALL' OR active=CASE WHEN :status='ACTIVE' THEN 1 ELSE 0 END)
        AND (:day=0 OR visitDay=:day) AND (name LIKE :pattern ESCAPE '\' OR contact LIKE :pattern ESCAPE '\' OR address LIKE :pattern ESCAPE '\')
        ORDER BY name COLLATE NOCASE,id LIMIT :limit OFFSET :offset""")
    fun observeMerchants(pattern:String,status:String,day:Int,limit:Int,offset:Long): Flow<List<Merchant>>
    @Query("SELECT * FROM merchants WHERE id=:id") fun observeMerchant(id:String): Flow<Merchant?>
    @Query("SELECT * FROM stands WHERE merchantId=:id ORDER BY normalizedCode,id LIMIT 100 OFFSET :offset") fun observeStands(id:String,offset:Long):Flow<List<Stand>>
    @Query("SELECT * FROM stands WHERE id=:id") fun observeStand(id:String):Flow<Stand?>
    @Query("SELECT * FROM stands WHERE merchantId=:id") suspend fun merchantStands(id:String):List<Stand>
    @Query("SELECT COUNT(*) FROM visits v JOIN stands s ON s.id=v.standId WHERE s.merchantId=:id AND v.status='OPEN'") suspend fun merchantOpenVisits(id:String):Int
    @Query("SELECT COUNT(*) FROM visits WHERE standId=:id AND status='OPEN'") suspend fun standOpenVisits(id:String):Int
    @Update suspend fun updateStand(value:Stand)
    @Query("""SELECT b.productId,p.skuNormalized,p.name,b.qty,p.active FROM stock_balances b JOIN products p ON p.id=b.productId
        WHERE b.locationId=:id AND b.qty>0 ORDER BY p.skuNormalized,p.id LIMIT 100 OFFSET :offset""") suspend fun locationStock(id:String,offset:Long):List<StandStock>
    @Query("""SELECT l.id, CASE WHEN l.type='CENTRAL' THEN 'Central' ELSE s.normalizedCode || ' — ' || m.name END AS label,l.standId
        FROM locations l LEFT JOIN stands s ON s.id=l.standId LEFT JOIN merchants m ON m.id=s.merchantId
        WHERE l.type='CENTRAL' OR (s.active=1 AND m.active=1) ORDER BY l.type,l.id LIMIT 100 OFFSET :offset""") suspend fun locationOptions(offset:Long):List<LocationOption>
    @Query("SELECT * FROM visits WHERE standId=:id ORDER BY createdAt DESC,id DESC LIMIT 100 OFFSET :offset") fun observeStandVisits(id:String,offset:Long):Flow<List<Visit>>
    @Query("SELECT * FROM stock_movements WHERE fromLocationId=:id OR toLocationId=:id ORDER BY occurredAt DESC,id DESC LIMIT 100 OFFSET :offset") fun observeStandMovements(id:String,offset:Long):Flow<List<StockMovement>>
    @Query("SELECT * FROM stock_movements WHERE referenceId=:id ORDER BY id LIMIT 100 OFFSET :offset") suspend fun deliveryMovements(id:String,offset:Long):List<StockMovement>
    @Query("SELECT * FROM merchants WHERE active=1 ORDER BY id LIMIT 100 OFFSET :offset") suspend fun activeMerchants(offset:Long):List<Merchant>
    @Query("SELECT COUNT(*) FROM merchants WHERE name=:name COLLATE NOCASE AND id!=:exceptId") suspend fun sameMerchantName(name:String,exceptId:String):Int
    @Query("""SELECT s.id FROM stands s JOIN merchants m ON s.merchantId=m.id WHERE s.active=1 AND m.active=1
        ORDER BY m.visitDay,m.name COLLATE NOCASE,s.normalizedCode,s.id LIMIT 100 OFFSET :offset""") suspend fun scheduleStandIds(offset:Long):List<String>
    @Insert suspend fun insertMerchant(value: Merchant)
    @Query("SELECT * FROM merchants WHERE id=:id") suspend fun merchant(id: String): Merchant?
    @Update suspend fun updateMerchant(value: Merchant)
    @Insert suspend fun insertStand(value: Stand)
    @Query("SELECT * FROM stands WHERE id=:id") suspend fun stand(id: String): Stand?
    @Query("SELECT * FROM stands WHERE normalizedCode=:code") suspend fun standByCode(code: String): Stand?
    @Insert suspend fun insertLocation(value: Location)
    @Query("SELECT * FROM locations WHERE id=:id") suspend fun location(id: String): Location?
    @Query("SELECT * FROM locations WHERE standId=:id") suspend fun standLocation(id: String): Location?
    @Query("SELECT COUNT(*) FROM locations WHERE type='CENTRAL'") suspend fun centralCount(): Int
    @Insert suspend fun insertSettings(value: Settings)
    @Query("SELECT * FROM settings WHERE id=1") suspend fun settings(): Settings?
    @Insert suspend fun insertMovement(value: StockMovement)
    @Upsert suspend fun putBalance(value: StockBalance)
    @Query("SELECT qty FROM stock_balances WHERE locationId=:location AND productId=:product") suspend fun balance(location: String, product: String): Long?
    @Query("SELECT * FROM stock_balances WHERE locationId=:location AND qty>0 ORDER BY productId") suspend fun balances(location: String): List<StockBalance>
    @Query("SELECT * FROM stock_balances") suspend fun allBalances(): List<StockBalance>
    @Query("SELECT * FROM stock_movements ORDER BY occurredAt,id") suspend fun movements(): List<StockMovement>
    @Query("SELECT COUNT(*) FROM stock_movements WHERE fromLocationId=:location OR toLocationId=:location") suspend fun revision(location: String): Long
    @Query("SELECT * FROM stock_movements WHERE referenceId=:ref AND type='SALE'") suspend fun saleMovements(ref: String): List<StockMovement>
    @Query("""SELECT v.id,v.standId,s.merchantId,m.name AS merchantName,s.normalizedCode AS standCode,v.periodStart,v.periodEnd,v.status,a.id AS settlementId
        FROM visits v JOIN stands s ON s.id=v.standId JOIN merchants m ON m.id=s.merchantId LEFT JOIN settlements a ON a.visitId=v.id
        WHERE (:status='ALL' OR v.status=:status) AND (:merchant='' OR s.merchantId=:merchant) AND (:stand='' OR s.id=:stand)
        AND v.periodStart<=:end AND v.periodEnd>=:start AND (m.name LIKE :pattern ESCAPE '\' OR s.normalizedCode LIKE :pattern ESCAPE '\')
        ORDER BY v.periodEnd DESC,v.id LIMIT 50 OFFSET :offset""")
    fun observeFinanceVisits(pattern:String,status:String,merchant:String,stand:String,start:String,end:String,offset:Long):Flow<List<com.printium.consign.domain.VisitSummary>>
    @Query("UPDATE visits SET draftRevision=:next,draftTaxCents=:tax WHERE id=:id AND status='OPEN' AND draftRevision=:expected")
    suspend fun updateDraft(id:String,expected:Long,next:Long,tax:Long):Int
    @Query("SELECT COUNT(*) FROM count_lines WHERE visitId=:id") suspend fun countLineCount(id:String):Int
    @Query("SELECT COUNT(*) FROM payments WHERE settlementId=:id") suspend fun paymentCount(id:String):Int
    @Query("SELECT COUNT(*) FROM sale_lines WHERE settlementId=:id") suspend fun saleLineCount(id:String):Int
    @Insert suspend fun insertVisit(value: Visit)
    @Query("SELECT * FROM visits WHERE id=:id") suspend fun visit(id: String): Visit?
    @Query("SELECT COUNT(*) FROM visits WHERE standId=:stand AND (status='OPEN' OR (status='CLOSED' AND periodStart<=:end AND periodEnd>=:start))") suspend fun conflicts(stand: String, start: String, end: String): Int
    @Query("UPDATE visits SET status=:status WHERE id=:id") suspend fun visitStatus(id: String, status: String)
    @Query("UPDATE visits SET stockRevision=:revision WHERE id=:id AND status='OPEN'") suspend fun visitRevision(id: String, revision: Long)
    @Query("DELETE FROM count_lines WHERE visitId=:id") suspend fun clearDraftCounts(id: String)
    @Insert suspend fun insertCount(value: CountLine)
    @Query("SELECT * FROM count_lines WHERE visitId=:id ORDER BY productId") suspend fun counts(id: String): List<CountLine>
    @Update suspend fun updateCount(value: CountLine)
    @Insert suspend fun insertSettlement(value: Settlement)
    @Query("SELECT * FROM settlements WHERE id=:id") suspend fun settlement(id: String): Settlement?
    @Query("SELECT * FROM settlements WHERE visitId=:visit") suspend fun settlementByVisit(visit: String): Settlement?
    @Query("UPDATE settlements SET status=:status WHERE id=:id") suspend fun settlementStatus(id: String, status: String)
    @Insert suspend fun insertSale(value: SaleLine)
    @Query("SELECT * FROM sale_lines WHERE settlementId=:id ORDER BY productId") suspend fun sales(id: String): List<SaleLine>
    @Insert suspend fun insertPayment(value: Payment)
    @Query("SELECT * FROM payments WHERE id=:id") suspend fun payment(id: String): Payment?
    @Query("SELECT * FROM payments WHERE settlementId=:id") suspend fun payments(id: String): List<Payment>
    @Query("SELECT * FROM payments WHERE reversalOf=:id") suspend fun reversal(id: String): Payment?
    @Insert suspend fun insertAudit(value: AuditEvent)
    @Query("SELECT * FROM audit_events WHERE operationId=:id") suspend fun audit(id: String): AuditEvent?
    @Query("SELECT COUNT(*) FROM audit_events") suspend fun auditCount(): Int
    @Query("SELECT * FROM settlements WHERE status='CLOSED' ORDER BY id") fun observeSettlements(): Flow<List<Settlement>>
}
