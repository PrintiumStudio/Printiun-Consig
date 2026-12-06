package com.printium.consign

import android.app.Application
import com.printium.consign.data.*
import kotlinx.coroutines.sync.withLock

class ConsignApplication : Application() {
    private val db by lazy { DatabaseProvider.get(this) }
    val maintenance by lazy { MaintenanceCoordinator.forDatabase(db) }
    val repository by lazy { CoreRepository(db) }
    val xmlImport by lazy { XmlImportReadRepository(db) }
    val catalog by lazy { CatalogReadRepository(db) }
    val operations by lazy { MerchantReadRepository(db) }
    val finance by lazy { FinanceReadRepository(db) }
    val financeJournal by lazy { FinanceOperationJournal(this,maintenance) }
    val receiptWriter by lazy { ReceiptPdfWriter(this) }
    val planning by lazy { PlanningReadRepository(db) }
    val planningJournal by lazy { PlanningOperationJournal(this,maintenance) }
    val photos by lazy { PhotoStore(this,db) }
    val reports by lazy { ReportReadRepository(db) }
    val reportCsv by lazy { ReportCsvWriter(this) }
    val reportPdf by lazy { ReportPdfWriter(this) }
    val backup by lazy { BackupRepository(this,db,photos,financeJournal,planningJournal,maintenance) }
    private val startupMutex=kotlinx.coroutines.sync.Mutex()
    @Volatile private var started=false
    suspend fun ensureStartup():Boolean=startupMutex.withLock { if(started&&!maintenance.recoveryRequired)true else backup.startup().also{started=it} }
}
