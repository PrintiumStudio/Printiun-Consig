package com.printium.consign.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
internal interface CoreDao {
    @Insert suspend fun insertProduct(value: Product)
    @Update suspend fun updateProduct(value: Product)
    @Query("SELECT * FROM products WHERE id=:id") suspend fun product(id: String): Product?
    @Query("SELECT * FROM products WHERE skuNormalized=:sku") suspend fun productBySku(sku: String): Product?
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
