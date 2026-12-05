package com.printium.consign.domain
import org.junit.Test
import org.junit.Assert.*
class RecoveryRulesTest{
    private val a="a".repeat(64);private val b="b".repeat(64);private val m=RestoreMarker("fixture",a,b)
    @Test fun PC07U09Before(){assertEquals("BEFORE",RecoveryRules.state(m,a,true))}
    @Test fun PC07U10After(){assertEquals("AFTER",RecoveryRules.state(m,b,true));assertEquals("EQUIVALENT",RecoveryRules.state(m.copy(after=a),a,true))}
    @Test fun PC07U11Mismatch(){assertEquals("BLOCKED",RecoveryRules.state(m,"c".repeat(64),true));assertEquals("BLOCKED",RecoveryRules.state(m,a,false));assertEquals("BLOCKED",RecoveryRules.state(m.copy(before="bad"),b,true))}
    @Test fun PC07U12Alias(){assertFalse(RecoveryRules.distinct("inode:1","inode:1"));assertTrue(RecoveryRules.distinct("inode:1","inode:2"))}
    @Test fun PC07U13Unknown(){assertFalse(RecoveryRules.distinct(null,"inode:2"));assertFalse(RecoveryRules.distinct("inode:1",null));assertFalse(RecoveryRules.distinct("","inode:2"))}
    @Test fun PC07U14Stale(){assertTrue(RecoveryRules.safety(a,a,a,true));assertFalse(RecoveryRules.safety(a,a,b,true));assertFalse(RecoveryRules.safety(a,a,a,false))}
    @Test fun PC07U15Repair(){assertTrue(RecoveryRules.repairAllowed(true,true,true,"RECUPERAR"));assertFalse(RecoveryRules.repairAllowed(false,true,true,"RECUPERAR"));assertFalse(RecoveryRules.repairAllowed(true,false,true,"RECUPERAR"))}
    @Test fun PC07U16Proof(){assertFalse(RecoveryRules.repairAllowed(true,true,false,"RECUPERAR"));assertFalse(RecoveryRules.repairAllowed(true,true,true,"RESTAURAR"))}
}
