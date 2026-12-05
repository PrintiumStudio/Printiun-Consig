package com.printium.consign.data

import com.printium.consign.domain.OperationResult
import org.junit.Assert.assertTrue

internal fun success(result: OperationResult): String {
    assertTrue("Expected success: $result",result is OperationResult.Success)
    return (result as OperationResult.Success).reference
}
internal data class Fixture(val product: String,val merchant: String,val stand: String,val location: String)
internal suspend fun fixture(repo: CoreRepository, dao: CoreDao, quantity: Long=50, capacity: Long=50): Fixture {
    repo.initialize()
    val p=success(repo.createProduct("product","TEST-SKU","Modelo fictício",500,100))
    val m=success(repo.createMerchant("merchant","Comércio fictício"))
    val s=success(repo.createStand("stand",m,"TEST-STAND",capacity,"2026-12-01"))
    val loc=requireNotNull(dao.standLocation(s)).id
    if (quantity>0) {
        success(repo.produce("production",p,quantity))
        success(repo.transfer("delivery",p,CoreRepository.CENTRAL,loc,quantity))
    }
    return Fixture(p,m,s,loc)
}
internal suspend fun closeTwenty(repo: CoreRepository, f: Fixture): String {
    val visit=success(repo.openVisit("visit",f.stand,"2026-12-01","2026-12-07"))
    return success(repo.closeVisit("close",visit,listOf(CoreRepository.CountInput(f.product,28,20,0,2,0,0))))
}
