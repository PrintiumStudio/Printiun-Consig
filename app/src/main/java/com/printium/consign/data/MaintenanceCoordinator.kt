package com.printium.consign.data
import com.printium.consign.domain.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.WeakHashMap

/** Shared by all app writers. A queued operation from a previous epoch is rejected. */
class MaintenanceCoordinator{
    private val mutex=Mutex()
    @Volatile private var blocked=false
    @Volatile private var maintenance=false
    @Volatile private var epoch=0L
    val recoveryRequired:Boolean get()=blocked
    fun blockForRecovery(){blocked=true}
    internal fun recovered(){blocked=false}
    suspend fun <T> write(action:suspend()->T):T{
        val expected=epoch
        if(blocked||maintenance)throw RuleViolation(Failure.STORAGE_FAILURE)
        return mutex.withLock{
            if(blocked||maintenance||expected!=epoch)throw RuleViolation(Failure.STORAGE_FAILURE)
            action()
        }
    }
    suspend fun <T> exclusive(recovery:Boolean=false,action:suspend()->T):T=mutex.withLock{
        require(recovery||!blocked)
        maintenance=true;epoch=Math.addExact(epoch,1)
        try{action()}finally{maintenance=false}
    }
    companion object{
        private val entries=WeakHashMap<ConsignDatabase,MaintenanceCoordinator>()
        fun forDatabase(db:ConsignDatabase)=synchronized(entries){entries.getOrPut(db){MaintenanceCoordinator()}}
    }
}
