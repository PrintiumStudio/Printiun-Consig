package com.printium.consign.data

import android.database.sqlite.SQLiteException
import androidx.room.withTransaction
import com.printium.consign.domain.*
import java.nio.charset.StandardCharsets.UTF_8
import java.security.MessageDigest
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class CoreRepository(private val db: ConsignDatabase, private val clock: () -> Long = System::currentTimeMillis) {
    private val dao = db.coreDao()
    private val maintenance=MaintenanceCoordinator.forDatabase(db)
    companion object { const val CENTRAL = "00000000-0000-0000-0000-000000000001" }
    data class Summary(val settlements: Int, val dueCents: Long)
    data class CountInput(val productId: String, val counted: Long, val sold: Long, val lost: Long,
        val damaged: Long, val returned: Long, val unresolved: Long, val discountCents: Long = 0)
    fun summaries(): Flow<Summary> = dao.observeSettlements().map { rows ->
        Summary(rows.size, rows.fold(0L) { total, s -> Money.add(total, s.printiumDueCents) })
    }
    suspend fun initialize() = maintenance.write { db.withTransaction {
        if (dao.settings() == null) dao.insertSettings(Settings())
        if (dao.location(CENTRAL) == null) dao.insertLocation(Location(CENTRAL, "CENTRAL", null))
        check(dao.centralCount() == 1)
    } }
    private fun id(key: String) = UUID.nameUUIDFromBytes(key.toByteArray(UTF_8)).toString()
    private fun clean(value: String): String = value.trim().also { require(it.isNotEmpty() && it.length <= 200) }
    private fun normalized(value: String) = clean(value).uppercase(Locale.ROOT)
    private fun digest(fields: List<String>): String = MessageDigest.getInstance("SHA-256")
        .digest(fields.joinToString("") { "${it.length}:$it" }.toByteArray(UTF_8))
        .joinToString("") { "%02x".format(Locale.ROOT, it.toInt() and 255) }
    private fun missing(): Nothing = throw RuleViolation(Failure.NOT_FOUND)
    private fun reject(failure: Failure): Nothing = throw RuleViolation(failure)
    private suspend fun perform(op: String, action: String, payload: List<String>, auditReason: String = "", body: suspend (String) -> String): OperationResult {
        return try {
            require(op.isNotBlank() && op.length <= 160)
            val hash = digest(listOf(action) + payload)
            maintenance.write { db.withTransaction {
                val prior = dao.audit(op)
                if (prior != null) {
                    if (prior.requestDigest != hash) reject(Failure.DUPLICATE_CONFLICT)
                    return@withTransaction OperationResult.Success(prior.resultRef, true)
                }
                val ref = body(id(op))
                dao.insertAudit(AuditEvent(id("audit:$op"), op, ref, action, clock(), auditReason, hash, ref))
                OperationResult.Success(ref)
            } }
        } catch (e: RuleViolation) { OperationResult.Rejected(e.failure) }
          catch (_: DateTimeParseException) { OperationResult.Rejected(Failure.INVALID_INPUT) }
          catch (_: ArithmeticException) { OperationResult.Rejected(Failure.INVALID_INPUT) }
          catch (_: IllegalArgumentException) { OperationResult.Rejected(Failure.INVALID_INPUT) }
          catch (_: SQLiteException) { OperationResult.Rejected(Failure.STORAGE_FAILURE) }
    }
    suspend fun createProduct(op: String, sku: String, name: String, price: Long, cost: Long?,
        category: String = "", variant: String = "") = perform(op, "PRODUCT_CREATE",
        listOf(sku.trim().uppercase(Locale.ROOT),name.trim(),price.toString(),cost.toString(),category.trim(),variant.trim())) { ref ->
        val key = normalized(sku)
        require(price >= 0 && (cost == null || cost >= 0))
        if (dao.productBySku(key) != null) reject(Failure.DUPLICATE_CONFLICT)
        dao.insertProduct(Product(ref,key,clean(name),category.trim(),variant.trim(),null,price,cost))
        ref
    }
    suspend fun updateProduct(op: String, productId: String, name: String, price: Long, cost: Long?, active: Boolean) =
        perform(op,"PRODUCT_UPDATE",listOf(productId,name.trim(),price.toString(),cost.toString(),active.toString())) { _ ->
            val p = dao.product(productId) ?: missing()
            require(price >= 0 && (cost == null || cost >= 0))
            val next=p.copy(name=clean(name),priceCents=price,costCents=cost,active=active)
            guardCommercialChange(p,next)
            dao.updateProduct(next.copy(catalogRevision=Math.addExact(p.catalogRevision,1L))); productId
        }
    private suspend fun guardCommercialChange(old: Product, next: Product) {
        if ((old.name!=next.name || old.priceCents!=next.priceCents || old.costCents!=next.costCents)
            && dao.openProductVisits(old.id)>0) reject(Failure.OPEN_VISIT)
    }
    private suspend fun attachPhoto(photo: Photo?): String? {
        if(photo==null) return null
        PhotoPolicy.safeName(photo.relativePath)
        require(photo.relativePath==PhotoPolicy.filename(photo.sha256) && photo.mime=="image/jpeg")
        val old=dao.photoByPath(photo.relativePath)
        if(old!=null) { require(old.sha256==photo.sha256 && old.mime==photo.mime); return old.id }
        dao.insertPhoto(photo); return photo.id
    }
    private fun catalogPayload(d: CatalogDraft)=listOf(d.sku.trim().uppercase(Locale.ROOT),d.name.trim(),d.category.trim(),d.variant.trim(),
        d.priceCents.toString(),d.costCents.toString(),d.reorderPointQty.toString(),d.active.toString())
    internal suspend fun createCatalogProduct(op:String,draft:CatalogDraft,photo:Photo?=null)=
        perform(op,"CATALOG_CREATE",catalogPayload(draft)+listOf(photo?.sha256.orEmpty())) { ref ->
            val d=CatalogRules.draft(draft)
            if(dao.productBySku(d.sku)!=null) reject(Failure.DUPLICATE_CONFLICT)
            dao.insertProduct(Product(ref,d.sku,d.name,d.category,d.variant,attachPhoto(photo),d.priceCents,d.costCents,d.active,d.reorderPointQty,0))
            ref
        }
    internal suspend fun editCatalogProduct(op:String,id:String,expectedRevision:Long,draft:CatalogDraft,
        photo:Photo?=null,removePhoto:Boolean=false)=perform(op,"CATALOG_EDIT",
        listOf(id,expectedRevision.toString())+catalogPayload(draft)+listOf(photo?.sha256.orEmpty(),removePhoto.toString())) {
        val old=dao.product(id) ?: missing()
        val revision=CatalogRules.nextRevision(expectedRevision,old.catalogRevision)
        require(draft.sku==old.skuNormalized && !(photo!=null && removePhoto))
        val next=old.copy(
            name=if(draft.name==old.name) old.name else CatalogRules.text(draft.name,120,true),
            category=if(draft.category==old.category) old.category else CatalogRules.text(draft.category,80),
            variant=if(draft.variant==old.variant) old.variant else CatalogRules.text(draft.variant,80),
            priceCents=if(draft.priceCents==old.priceCents) old.priceCents else CatalogRules.cents(draft.priceCents),
            costCents=if(draft.costCents==old.costCents) old.costCents else draft.costCents?.let(CatalogRules::cents),
            active=draft.active,reorderPointQty=CatalogRules.threshold(draft.reorderPointQty),catalogRevision=revision)
        guardCommercialChange(old,next)
        val photoId=when { removePhoto->null; photo!=null->attachPhoto(photo); else->old.photoId }
        dao.updateProduct(next.copy(photoId=photoId))
        if(old.photoId!=null && old.photoId!=photoId) dao.deleteUnusedPhoto(old.photoId)
        id
    }
    suspend fun setCatalogActive(op:String,id:String,expectedRevision:Long,active:Boolean)=
        perform(op,"CATALOG_ACTIVE",listOf(id,expectedRevision.toString(),active.toString())) {
            val old=dao.product(id) ?: missing()
            dao.updateProduct(old.copy(active=active,catalogRevision=CatalogRules.nextRevision(expectedRevision,old.catalogRevision)))
            id
        }
    suspend fun reconcileCentral(op:String,id:String,expectedQty:Long,countedQty:Long,reason:String)=
        perform(op,"CENTRAL_ADJUST",listOf(id,expectedQty.toString(),countedQty.toString(),reason.trim()),reason.trim()) { ref ->
            val product=dao.product(id) ?: missing()
            val why=CatalogRules.text(reason,200,true)
            val delta=InventoryRules.delta(expectedQty,countedQty,dao.balance(CENTRAL,id)?:0)
            if(delta>0) {
                require(product.active)
                movement("$ref:0",id,null,CENTRAL,delta,"ADJUST_IN",ref,why)
            } else movement("$ref:0",id,CENTRAL,null,-delta,"ADJUST_OUT",ref,why)
            ref
        }
    @Suppress("unused")
    suspend fun createMerchant(op: String, name: String, bps: Int = 3000, day: Int = 1,
        contact: String = "", address: String = "") =
        perform(op,"MERCHANT_CREATE",listOf(name.trim(),bps.toString(),day.toString(),contact.trim(),address.trim())) { ref ->
            val d=MerchantRules.draft(MerchantDraft(name,contact,address,bps,day))
            dao.insertMerchant(Merchant(ref,d.name,d.contact,d.address,d.commissionBps,d.visitDay)); ref
        }
    suspend fun updateCommission(op: String, merchantId: String, bps: Int) =
        perform(op,"COMMISSION_UPDATE",listOf(merchantId,bps.toString())) { _ ->
            require(bps in 0..10000)
            val m=dao.merchant(merchantId) ?: missing()
            if(m.commissionBps!=bps && dao.merchantOpenVisits(merchantId)>0)reject(Failure.OPEN_VISIT)
            dao.updateMerchant(m.copy(commissionBps=bps)); merchantId
        }
    suspend fun createStand(op: String, merchantId: String, code: String, capacity: Long, date: String) =
        perform(op,"STAND_CREATE",listOf(merchantId,code.trim().uppercase(Locale.ROOT),capacity.toString(),date)) { ref ->
            val m = dao.merchant(merchantId) ?: missing()
            require(m.active)
            val d=StandRules.draft(StandDraft(code,capacity,date))
            val key=d.code
            if (dao.standByCode(key)!=null) reject(Failure.DUPLICATE_CONFLICT)
            dao.insertStand(Stand(ref,merchantId,key,capacity,date))
            dao.insertLocation(Location(id("location:$ref"),"STAND",ref)); ref
        }
    private fun merchantFields(m:Merchant)=listOf(m.id,m.name,m.contact,m.address,m.commissionBps.toString(),m.visitDay.toString(),m.active.toString())
    private fun standFields(s:Stand)=listOf(s.id,s.merchantId,s.normalizedCode,s.capacity.toString(),s.installedDate,s.active.toString())
    suspend fun editMerchant(op:String,expected:Merchant,draft:MerchantDraft)=perform(op,"MERCHANT_EDIT",
        merchantFields(expected)+listOf(draft.name,draft.contact,draft.address,draft.commissionBps.toString(),draft.visitDay.toString())){
        val current=dao.merchant(expected.id)?:missing()
        MerchantRules.checkSnapshot(expected,current)
        val next=MerchantRules.edit(current,draft)
        if(next.commissionBps!=current.commissionBps && dao.merchantOpenVisits(current.id)>0)reject(Failure.OPEN_VISIT)
        dao.updateMerchant(next);current.id
    }
    suspend fun setMerchantActive(op:String,expected:Merchant,active:Boolean)=perform(op,"MERCHANT_ACTIVE",merchantFields(expected)+active.toString()){
        val current=dao.merchant(expected.id)?:missing()
        MerchantRules.checkSnapshot(expected,current)
        if(!active){
            if(dao.merchantOpenVisits(current.id)>0)reject(Failure.OPEN_VISIT)
            for(s in dao.merchantStands(current.id)){
                val loc=dao.standLocation(s.id)?:missing()
                if(s.active || dao.balances(loc.id).isNotEmpty())reject(Failure.CANCEL_BLOCKED)
            }
        }
        dao.updateMerchant(current.copy(active=active));current.id
    }
    suspend fun editStand(op:String,expected:Stand,draft:StandDraft)=perform(op,"STAND_EDIT",standFields(expected)+listOf(draft.code,draft.capacity.toString(),draft.installedDate)){
        val current=dao.stand(expected.id)?:missing()
        StandRules.checkSnapshot(expected,current)
        require(draft.code==current.normalizedCode)
        val capacity=if(draft.capacity==current.capacity)current.capacity else StandRules.capacity(draft.capacity)
        val date=if(draft.installedDate==current.installedDate)current.installedDate else StandRules.date(draft.installedDate)
        val loc=dao.standLocation(current.id)?:missing()
        StandRules.checkCapacity(StandRules.total(dao.balances(loc.id).map{it.qty}),capacity)
        dao.updateStand(current.copy(capacity=capacity,installedDate=date));current.id
    }
    suspend fun setStandActive(op:String,expected:Stand,active:Boolean)=perform(op,"STAND_ACTIVE",standFields(expected)+active.toString()){
        val current=dao.stand(expected.id)?:missing()
        StandRules.checkSnapshot(expected,current)
        val loc=dao.standLocation(current.id)?:missing()
        if(active)require((dao.merchant(current.merchantId)?:missing()).active)
        else StandRules.canDeactivate(StandRules.total(dao.balances(loc.id).map{it.qty}),dao.standOpenVisits(current.id))
        dao.updateStand(current.copy(active=active));current.id
    }
    suspend fun transferBatch(op:String,from:String,to:String,expectedFromRevision:Long,expectedToRevision:Long,
        lines:List<TransferLine>,reason:String):OperationResult {
        val ordered=lines.sortedBy{it.productId}
        return perform(op,"TRANSFER_BATCH",listOf(from,to,expectedFromRevision.toString(),expectedToRevision.toString(),reason.trim())+
            ordered.flatMap{listOf(it.productId,it.qty.toString())},reason.trim()){ref->transferBatchInside(ref,from,to,expectedFromRevision,expectedToRevision,ordered,reason)}
    }
    private suspend fun transferBatchInside(ref:String,from:String,to:String,expectedFromRevision:Long,expectedToRevision:Long,ordered:List<TransferLine>,reason:String):String{

            val valid=TransferRules.lines(from,to,ordered)
            val why=TransferRules.reason(reason)
            val source=dao.location(from)?:missing()
            val destination=dao.location(to)?:missing()
            for(loc in listOf(source,destination)){
                if(loc.type=="STAND"){
                    val stand=dao.stand(requireNotNull(loc.standId))?:missing()
                    if(dao.standOpenVisits(stand.id)>0)reject(Failure.OPEN_VISIT)
                    if(loc.id==to)require(stand.active && (dao.merchant(stand.merchantId)?:missing()).active)
                }else require(loc.type=="CENTRAL" && loc.id==CENTRAL)
            }
            TransferRules.revision(expectedFromRevision,dao.revision(from))
            TransferRules.revision(expectedToRevision,dao.revision(to))
            for(line in valid){
                val product=dao.product(line.productId)?:missing()
                if(to!=CENTRAL)require(product.active)
                StockRules.debit(dao.balance(from,line.productId)?:0,line.qty)
            }
            if(destination.type=="STAND"){
                val stand=dao.stand(requireNotNull(destination.standId))?:missing()
                TransferRules.capacity(StandRules.total(dao.balances(to).map{it.qty}),valid,stand.capacity)
            }
            valid.forEachIndexed{index,line->movement("$ref:$index",line.productId,from,to,line.qty,if(to==CENTRAL)"RETURN" else "TRANSFER",ref,why)}
            return ref
    }
    private suspend fun planningConfirm(op:String,kind:String,r:PlanRequest,expected:String):OperationResult{
        if(r.kind!=kind)return OperationResult.Rejected(Failure.INVALID_INPUT)
        return perform(op,"PLAN_"+kind,PlanningFingerprint.canonical(r)+listOf(expected),r.reason.trim()){ref->
            val p=PlanningReadRepository(db).previewUnsafe(r)
            PlanningFingerprint.verify(expected,p.fingerprint)
            val why=TransferRules.reason(r.reason)
            if(kind=="PRODUCTION"){
                r.deliveries.sortedBy{it.productId}.forEachIndexed{i,l->movement("$ref:$i",l.productId,null,CENTRAL,l.qty,"PRODUCTION",ref,why)}
            }else{
                val loc=dao.standLocation(r.standId)?:missing()
                if(kind=="REPLENISH"){
                    transferBatchInside(ref,CENTRAL,loc.id,p.centralRevision,requireNotNull(p.standRevision),r.deliveries.sortedBy{it.productId},why)
                }else{
                    r.returns.sortedBy{it.productId}.forEachIndexed{i,l->movement("$ref:return:$i",l.productId,loc.id,CENTRAL,l.qty,"RETURN",ref,why)}
                    r.deliveries.sortedBy{it.productId}.forEachIndexed{i,l->movement("$ref:deliver:$i",l.productId,CENTRAL,loc.id,l.qty,"TRANSFER",ref,why)}
                }
            }
            ref
        }
    }
    suspend fun confirmReplenishment(op:String,expected:String,r:PlanRequest)=planningConfirm(op,"REPLENISH",r,expected)
    suspend fun confirmRotation(op:String,expected:String,r:PlanRequest)=planningConfirm(op,"ROTATION",r,expected)
    suspend fun confirmProduction(op:String,expected:String,r:PlanRequest)=planningConfirm(op,"PRODUCTION",r,expected)
        suspend fun cancelVisit(op:String,visitId:String,reason:String)=perform(op,"VISIT_CANCEL",listOf(visitId,reason.trim()),reason.trim()){
        TransferRules.reason(reason)
        val visit=dao.visit(visitId)?:missing()
        if(visit.status!="OPEN" || dao.settlementByVisit(visitId)!=null)reject(Failure.CLOSED_VISIT)
        dao.visitStatus(visitId,"CANCELLED");visitId
    }
    private suspend fun movement(event: String, product: String, from: String?, to: String?, qty: Long,
        type: String, reference: String, reason: String="", reversalOf: String?=null) {
        StockRules.distinct(from,to); require(qty > 0)
        val p=dao.product(product) ?: missing()
        if (type=="PRODUCTION" || type=="ADJUST_IN") require(p.active && from==null && to==CENTRAL)
        if (type=="ADJUST_OUT") require(from==CENTRAL && to==null)
        if (type.startsWith("ADJUST_")) require(reason.isNotBlank())
        if (type=="TRANSFER" || type=="RETURN") require(from!=null && to!=null)
        if (type in setOf("SALE","LOSS","DAMAGE")) require(from!=null && to==null)
        if (from!=null) {
            dao.location(from) ?: missing()
            val old=dao.balance(from,product) ?: 0
            dao.putBalance(StockBalance(from,product,StockRules.debit(old,qty)))
        }
        if (to!=null) {
            val location=dao.location(to) ?: missing()
            if (location.type=="STAND") {
                val stand=dao.stand(requireNotNull(location.standId)) ?: missing()
                require(stand.active)
                val total=dao.balances(to).fold(0L){ sum, b -> Math.addExact(sum,b.qty) }
                StockRules.capacity(total,qty,stand.capacity)
            } else require(location.type=="CENTRAL" && to==CENTRAL)
            dao.putBalance(StockBalance(to,product,StockRules.credit(dao.balance(to,product)?:0,qty)))
        }
        dao.insertMovement(StockMovement(id("movement:$event"),event,product,from,to,qty,type,clock(),reference,reason,reversalOf))
    }
    suspend fun produce(op: String, productId: String, qty: Long) =
        perform(op,"PRODUCTION",listOf(productId,qty.toString())) { ref ->
            InventoryRules.quantity(qty)
            movement("$ref:0",productId,null,CENTRAL,qty,"PRODUCTION",ref); ref
        }
    suspend fun transfer(op: String, productId: String, from: String, to: String, qty: Long) =
        perform(op,"TRANSFER",listOf(productId,from,to,qty.toString())) { ref ->
            if (to!=CENTRAL) require((dao.product(productId) ?: missing()).active)
            movement("$ref:0",productId,from,to,qty,"TRANSFER",ref); ref
        }
    suspend fun openVisit(op: String, standId: String, start: String, end: String) =
        perform(op,"VISIT_OPEN",listOf(standId,start,end)) { ref ->
            SettlementRules.period(start,end)
            val stand=dao.stand(standId) ?: missing()
            require(stand.active && (dao.merchant(stand.merchantId) ?: missing()).active)
            if (dao.conflicts(standId,start,end)>0) reject(Failure.CLOSED_VISIT)
            val loc=dao.standLocation(standId) ?: missing()
            dao.insertVisit(Visit(ref,standId,start,end,"OPEN",clock(),dao.revision(loc.id)))
            dao.balances(loc.id).forEach { b ->
                dao.insertCount(CountLine(ref,b.productId,b.qty,0,0,0,0,0,b.qty))
            }
            ref
        }
    suspend fun refreshVisit(op: String, visitId: String, reason: String) =
        perform(op,"VISIT_RECOUNT",listOf(visitId,reason.trim())) { _ ->
            clean(reason)
            val v=dao.visit(visitId) ?: missing()
            if(v.status!="OPEN" || dao.settlementByVisit(visitId)!=null) reject(Failure.CLOSED_VISIT)
            val loc=dao.standLocation(v.standId) ?: missing()
            // Only draft lines can be replaced; the audit event records the recount operation.
            dao.clearDraftCounts(visitId)
            dao.balances(loc.id).forEach { b ->
                dao.insertCount(CountLine(visitId,b.productId,b.qty,0,0,0,0,0,b.qty))
            }
            dao.visitRevision(visitId,dao.revision(loc.id))
            check(dao.updateDraft(visitId,v.draftRevision,Math.addExact(v.draftRevision,1L),0)==1); visitId
        }
    suspend fun closeVisit(op: String, visitId: String, inputs: List<CountInput>, taxCents: Long = 0): OperationResult {
        val ordered=inputs.sortedBy { it.productId }
        val fields=listOf(visitId,taxCents.toString()) + ordered.flatMap {
            listOf(it.productId,it.counted,it.sold,it.lost,it.damaged,it.returned,it.unresolved,it.discountCents).map { v -> v.toString() }
        }
        return perform(op,"VISIT_CLOSE",fields) { ref -> closeInside(ref,visitId,ordered,taxCents) }
    }
    private suspend fun closeInside(ref:String,visitId:String,ordered:List<CountInput>,taxCents:Long):String{
            val visit=dao.visit(visitId) ?: missing()
            if (visit.status!="OPEN" || dao.settlementByVisit(visitId)!=null) reject(Failure.CLOSED_VISIT)
            val stand=dao.stand(visit.standId) ?: missing()
            val merchant=dao.merchant(stand.merchantId) ?: missing()
            val location=dao.standLocation(stand.id) ?: missing()
            if (dao.revision(location.id)!=visit.stockRevision) reject(Failure.UNRESOLVED_COUNT)
            val saved=dao.counts(visitId)
            if (ordered.map{it.productId}!=saved.map{it.productId}) reject(Failure.UNRESOLVED_COUNT)
            val lines=mutableListOf<SaleLine>()
            for ((initial, input) in saved.zip(ordered)) {
                if ((dao.balance(location.id,input.productId)?:0)!=initial.expectedQty) reject(Failure.UNRESOLVED_COUNT)
                StockRules.reconcile(StockRules.Count(initial.expectedQty,input.counted,input.sold,input.lost,input.damaged,input.returned,input.unresolved))
                require(input.discountCents>=0)
                val product=dao.product(input.productId) ?: missing()
                if (input.sold>0) lines.add(SaleLine(id("sale:$ref:${product.id}"),ref,product.id,
                    product.skuNormalized,product.name,input.sold,product.priceCents,product.costCents,
                    input.discountCents,Money.net(Money.gross(input.sold,product.priceCents),input.discountCents)))
                else require(input.discountCents==0L)
            }
            val totals=SettlementRules.totals(lines.map{ SettlementRules.Line(it.qty,it.priceCents,it.discountCents,it.costCents) },merchant.commissionBps,taxCents)
            dao.insertSettlement(Settlement(ref,visitId,visit.periodStart,visit.periodEnd,merchant.commissionBps,totals.gross,totals.discounts,totals.tax,totals.commission,totals.due,"CLOSED",clock(),merchant.name,stand.normalizedCode))
            lines.forEach{dao.insertSale(it)}
            for ((initial,input) in saved.zip(ordered)) {
                val key="$ref:${input.productId}"
                if(input.sold>0) movement("$key:sale",input.productId,location.id,null,input.sold,"SALE",ref)
                if(input.lost>0) movement("$key:lost",input.productId,location.id,null,input.lost,"LOSS",ref)
                if(input.damaged>0) movement("$key:damaged",input.productId,location.id,null,input.damaged,"DAMAGE",ref)
                if(input.returned>0) movement("$key:return",input.productId,location.id,CENTRAL,input.returned,"RETURN",ref)
                dao.updateCount(initial.copy(countedQty=input.counted,soldQty=input.sold,lostQty=input.lost,damagedQty=input.damaged,returnedQty=input.returned,unresolvedQty=0,draftDiscountCents=input.discountCents))
            }
            check(dao.updateDraft(visitId,visit.draftRevision,Math.addExact(visit.draftRevision,1L),taxCents)==1)
            dao.visitStatus(visitId,"CLOSED"); return ref

    }
    suspend fun saveCountDraft(op:String,visitId:String,expectedDraftRevision:Long,expectedStockRevision:Long,changes:List<CountEdit>,tax:Long):OperationResult{
        val sorted=changes.sortedBy{it.productId}
        return perform(op,"COUNT_DRAFT",listOf(visitId,expectedDraftRevision.toString(),expectedStockRevision.toString(),tax.toString())+sorted.flatMap{listOf(it.productId,it.counted,it.sold,it.lost,it.damaged,it.returned,it.discount).map{v->v.toString()}}){
            saveCountDraftInside(visitId,expectedDraftRevision,expectedStockRevision,sorted,tax)
        }
    }
    private suspend fun saveCountDraftInside(visitId:String,expectedDraftRevision:Long,expectedStockRevision:Long,sorted:List<CountEdit>,tax:Long):String{
            val v=dao.visit(visitId)?:missing()
            if(v.status!="OPEN")reject(Failure.CLOSED_VISIT)
            val loc=dao.standLocation(v.standId)?:missing()
            if(v.draftRevision!=expectedDraftRevision||v.stockRevision!=expectedStockRevision||dao.revision(loc.id)!=expectedStockRevision)reject(Failure.STALE_REVISION)
            CatalogRules.cents(tax);FinanceRules.bounded(sorted.size);FinanceRules.bounded(dao.countLineCount(visitId))
            require(sorted.map{it.productId}.distinct().size==sorted.size)
            val current=dao.counts(visitId).associateBy{it.productId}
            for(c in sorted){
                val old=current[c.productId]?:missing();val p=dao.product(c.productId)?:missing()
                dao.updateCount(CountDraftRules.apply(old,c,p.priceCents))
            }
            if(dao.updateDraft(visitId,expectedDraftRevision,Math.addExact(expectedDraftRevision,1L),tax)!=1)reject(Failure.STALE_REVISION)
            return visitId
    }
    /** XML is only a proposal: all approved receipts and transfers share one atomic audit operation. */
    internal suspend fun importInitialXml(r:XmlInitialRequest):OperationResult {
        val op=try{XmlImportRules.operationId(r.importId,XmlInventoryMode.INITIAL_INVENTORY,r.standId)}
            catch(_:IllegalArgumentException){return OperationResult.Rejected(Failure.INVALID_INPUT)}
        val fields=listOf(r.importId,r.standId,r.standCode,r.centralRevision.toString(),r.standRevision.toString(),r.capacity.toString(),r.reason.trim())+
            r.rows.sortedBy{it.draft.sku}.flatMap{l->catalogPayload(l.draft)+listOf(l.existingId.orEmpty(),l.expectedProductRevision.toString(),l.qty.toString(),l.source.name,l.quantityReviewed.toString(),l.priceReviewed.toString())}
        return perform(op,"SPI_INITIAL",fields,r.reason.trim()){ref->
            val rows=XmlImportRules.initialBatch(r.rows)
            val why=TransferRules.reason(r.reason)
            val s=dao.stand(r.standId)?:missing()
            val m=dao.merchant(s.merchantId)?:missing()
            require(s.active&&m.active&&s.normalizedCode==CatalogRules.sku(r.standCode))
            if(s.capacity!=r.capacity)reject(Failure.STALE_REVISION)
            val loc=dao.standLocation(s.id)?:missing()
            if(dao.standOpenVisits(s.id)>0)reject(Failure.OPEN_VISIT)
            require(dao.balances(loc.id).isEmpty())
            TransferRules.revision(r.centralRevision,dao.revision(CENTRAL))
            TransferRules.revision(r.standRevision,dao.revision(loc.id))
            StandRules.checkCapacity(StandRules.total(rows.map{it.qty}),s.capacity)
            val resolved=rows.mapIndexed{i,l->
                val found=dao.productBySku(l.draft.sku)
                if(l.existingId==null){
                    if(found!=null)reject(Failure.DUPLICATE_CONFLICT)
                    require(l.draft.active&&l.draft.costCents==null&&l.draft.reorderPointQty==null)
                    Product(id("$ref:product:$i"),l.draft.sku,l.draft.name,l.draft.category,l.draft.variant,null,l.draft.priceCents,null)
                }else{
                    val p=found?:missing()
                    if(p.id!=l.existingId||p.catalogRevision!=l.expectedProductRevision)reject(Failure.STALE_REVISION)
                    require(p.active&&p.priceCents==l.draft.priceCents&&p.name==l.draft.name&&p.category==l.draft.category&&p.variant==l.draft.variant)
                    if(l.source==XmlStockSource.EXISTING_CENTRAL)StockRules.debit(dao.balance(CENTRAL,p.id)?:0,l.qty)
                    p
                }
            }
            rows.zip(resolved).forEachIndexed{i,(l,p)->
                if(l.existingId==null)dao.insertProduct(p)
                if(l.source==XmlStockSource.DECLARED_PHYSICAL_RECEIPT)movement("$ref:receipt:$i",p.id,null,CENTRAL,l.qty,"ADJUST_IN",ref,why)
            }
            transferBatchInside(ref,CENTRAL,loc.id,dao.revision(CENTRAL),r.standRevision,
                rows.zip(resolved).map{(l,p)->TransferLine(p.id,l.qty)},why)
        }
    }
    /** Save only a reviewed visit draft; settlement remains the existing separate confirmation. */
    internal suspend fun importCountXml(r:XmlCountRequest):OperationResult {
        val op=try{XmlImportRules.operationId(r.importId,XmlInventoryMode.COUNT_REVIEW,r.standId,r.visitId)}
            catch(_:IllegalArgumentException){return OperationResult.Rejected(Failure.INVALID_INPUT)}
        val rows=r.rows.sortedBy{it.edit.productId}
        val fields=listOf(r.importId,r.standId,r.visitId,r.draftRevision.toString(),r.stockRevision.toString(),r.reason.trim())+
            rows.flatMap{l->val e=l.edit;listOf(e.productId,e.counted,e.sold,e.lost,e.damaged,e.returned,e.discount,l.expectedProductRevision,l.quantityReviewed).map{it.toString()}}
        return perform(op,"SPI_COUNT",fields,r.reason.trim()){
            TransferRules.reason(r.reason)
            require(rows.size in 1..XmlImportRules.MAX_ROWS&&rows.map{it.edit.productId}.distinct().size==rows.size)
            val v=dao.visit(r.visitId)?:missing()
            require(v.standId==r.standId)
            val s=dao.stand(r.standId)?:missing()
            require(s.active&&(dao.merchant(s.merchantId)?:missing()).active)
            val old=dao.counts(v.id).associateBy{it.productId}
            rows.forEach{l->
                require(l.quantityReviewed)
                val p=dao.product(l.edit.productId)?:missing()
                if(p.catalogRevision!=l.expectedProductRevision)reject(Failure.STALE_REVISION)
                val row=old[p.id]?:missing()
                require(l.edit.discount==row.draftDiscountCents)
                XmlImportRules.classify(row.expectedQty,l.edit.counted,l.edit.sold,l.edit.lost,l.edit.damaged,l.edit.returned)
            }
            saveCountDraftInside(v.id,r.draftRevision,r.stockRevision,rows.map{it.edit},v.draftTaxCents)
        }
    }
    suspend fun confirmSettlement(op:String,visitId:String,fingerprint:String)=perform(op,"FINANCE_CLOSE",listOf(visitId,fingerprint)){ref->
        val review=FinanceReadRepository(db).reviewUnsafe(visitId);FinanceRules.verify(fingerprint,review.fingerprint)
        closeInside(ref,visitId,review.draft.rows.map{r->val c=r.count;CountInput(c.productId,c.countedQty,c.soldQty,c.lostQty,c.damagedQty,c.returnedQty,c.unresolvedQty,c.draftDiscountCents)},review.draft.visit.draftTaxCents)
    }
    suspend fun recordPayment(op: String, settlementId: String, amount: Long, method: String, reference: String="") =
        perform(op,"PAYMENT",listOf(settlementId,amount.toString(),method.trim().uppercase(Locale.ROOT),reference.trim())) { ref -> paymentInside(ref,settlementId,amount,method,reference) }
    private suspend fun paymentInside(ref:String,settlementId:String,amount:Long,method:String,reference:String):String{

            SettlementRules.payment(amount)
            val settlement=dao.settlement(settlementId) ?: missing()
            if (settlement.status!="CLOSED") reject(Failure.CLOSED_VISIT)
            Money.add(netReceived(settlementId),amount)
            dao.insertPayment(Payment(ref,settlementId,amount,normalized(method),clock(),reference.trim())); return ref
    }
    suspend fun reversePayment(op: String, paymentId: String, reason: String) =
        perform(op,"PAYMENT_REVERSE",listOf(paymentId,reason.trim())) { ref -> reverseInside(ref,paymentId,reason) }
    private suspend fun reverseInside(ref:String,paymentId:String,reason:String):String{

            val p=dao.payment(paymentId) ?: missing()
            require(reason.isNotBlank() && p.reversalOf==null)
            if(dao.reversal(paymentId)!=null) reject(Failure.DUPLICATE_CONFLICT)
            require((dao.settlement(p.settlementId) ?: missing()).status=="CLOSED")
            dao.insertPayment(Payment(ref,p.settlementId,p.amountCents,p.method,clock(),clean(reason),p.id)); return ref
    }
    private suspend fun netReceived(settlement: String): Long {
        val rows=dao.payments(settlement)
        val reversed=rows.mapNotNull{it.reversalOf}.toSet()
        return rows.filter{it.reversalOf==null && it.id !in reversed}.fold(0L){ sum,p -> Money.add(sum,p.amountCents) }
    }
    suspend fun paymentBalance(settlementId: String): Long = db.withTransaction {
        val s=dao.settlement(settlementId) ?: missing()
        Money.balance(if(s.status=="REVERSED") 0 else s.printiumDueCents,netReceived(settlementId))
    }
    suspend fun cancelSettlement(op: String, settlementId: String, returned: Boolean, reason: String) =
        perform(op,"SETTLEMENT_CANCEL",listOf(settlementId,returned.toString(),reason.trim())) { ref -> cancelInside(ref,settlementId,returned,reason) }
    private suspend fun cancelInside(ref:String,settlementId:String,returned:Boolean,reason:String):String{

            val s=dao.settlement(settlementId) ?: missing()
            if (s.status!="CLOSED") reject(Failure.CLOSED_VISIT)
            SettlementRules.cancellable(netReceived(settlementId),returned,reason)
            for (m in dao.saleMovements(settlementId)) {
                movement("$ref:${m.id}",m.productId,null,requireNotNull(m.fromLocationId),m.qty,"REVERSAL",ref,clean(reason),m.id)
            }
            dao.settlementStatus(settlementId,"REVERSED"); dao.visitStatus(s.visitId,"REVERSED"); return ref
    }
    suspend fun confirmPayment(op:String,id:String,fingerprint:String,amount:Long,method:String,reference:String,allowExcess:Boolean)=
        perform(op,"FINANCE_PAYMENT",listOf(id,fingerprint,amount.toString(),method,reference,allowExcess.toString())){ref->
            val d=FinanceReadRepository(db).detailUnsafe(id);FinanceRules.verify(fingerprint,d.fingerprint)
            FinanceRules.payment(amount,method,reference,d.balance,allowExcess)
            paymentInside(ref,id,amount,method,reference)
        }
    suspend fun confirmReversal(op:String,id:String,paymentId:String,fingerprint:String,reason:String)=
        perform(op,"FINANCE_REVERSE",listOf(id,paymentId,fingerprint,reason.trim()),reason.trim()){ref->
            val d=FinanceReadRepository(db).detailUnsafe(id);FinanceRules.verify(fingerprint,d.fingerprint)
            require(d.payments.any{it.id==paymentId});TransferRules.reason(reason)
            reverseInside(ref,paymentId,reason)
        }
    suspend fun confirmCancellation(op:String,id:String,fingerprint:String,returned:Boolean,reason:String)=
        perform(op,"FINANCE_CANCEL",listOf(id,fingerprint,returned.toString(),reason.trim()),reason.trim()){ref->
            val d=FinanceReadRepository(db).detailUnsafe(id);FinanceRules.verify(fingerprint,d.fingerprint)
            TransferRules.reason(reason)
            cancelInside(ref,id,returned,reason)
        }
}
