package com.printium.consign.data
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.printium.consign.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*
import java.time.*
class StandRepositoryTest{
    private lateinit var db:ConsignDatabase
    private lateinit var repo:CoreRepository
    private lateinit var dao:CoreDao
    @Before fun setup(){db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),ConsignDatabase::class.java).build();repo=CoreRepository(db);dao=db.coreDao()}
    @After fun cleanup(){db.close()}
    private fun rejected(f:Failure,r:OperationResult){assertEquals(OperationResult.Rejected(f),r)}
    @Test fun PC03I07Code(){runBlocking{val f=fixture(repo,dao);rejected(Failure.DUPLICATE_CONFLICT,repo.createStand("duplicate",f.merchant," test-stand ",50,"2026-12-01"))}}
    @Test fun PC03I08Location(){runBlocking{val f=fixture(repo,dao,0);assertEquals(f.stand,dao.location(f.location)!!.standId);assertEquals("STAND",dao.location(f.location)!!.type)}}
    @Test fun PC03I09Edit(){runBlocking{val f=fixture(repo,dao);val s=dao.stand(f.stand)!!;success(repo.editStand("edit",s,StandDraft(s.normalizedCode,80,s.installedDate)));assertEquals(80L,dao.stand(f.stand)!!.capacity)}}
    @Test fun PC03I10Capacity(){runBlocking{val f=fixture(repo,dao);val s=dao.stand(f.stand)!!;rejected(Failure.CAPACITY,repo.editStand("edit",s,StandDraft(s.normalizedCode,49,s.installedDate)));assertEquals(50L,dao.stand(f.stand)!!.capacity)}}
    @Test fun PC03I11Deactivate(){runBlocking{val f=fixture(repo,dao,0);success(repo.setStandActive("off",dao.stand(f.stand)!!,false));assertFalse(dao.stand(f.stand)!!.active);success(repo.setStandActive("on",dao.stand(f.stand)!!,true));assertTrue(dao.stand(f.stand)!!.active)}}
    @Test fun PC03I12Protection(){runBlocking{val f=fixture(repo,dao,0);success(repo.openVisit("v",f.stand,"2026-12-01","2026-12-07"));rejected(Failure.OPEN_VISIT,repo.setStandActive("off",dao.stand(f.stand)!!,false));rejected(Failure.OPEN_VISIT,repo.setMerchantActive("offm",dao.merchant(f.merchant)!!,false))}}
}
