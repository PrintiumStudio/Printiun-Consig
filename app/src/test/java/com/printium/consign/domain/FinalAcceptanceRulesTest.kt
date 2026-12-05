package com.printium.consign.domain
import org.junit.Test
import org.junit.Assert.*
class FinalAcceptanceRulesTest{
    private val c="a".repeat(64)
    private val evidence=(1..10).map{GateEvidence(it,c,true,true,"fixture-"+it)}
    @Test fun PC07U01All(){assertEquals(10,FinalAcceptanceRules.approved(c,evidence))}
    @Test fun PC07U02Duplicate(){assertThrows(IllegalArgumentException::class.java){FinalAcceptanceRules.approved(c,evidence+evidence.first())}}
    @Test fun PC07U03Commit(){assertEquals(9,FinalAcceptanceRules.approved(c,evidence.dropLast(1)+evidence.last().copy(commit="b".repeat(64))))}
    @Test fun PC07U04Manual(){assertEquals(9,FinalAcceptanceRules.approved(c,evidence.dropLast(1)+evidence.last().copy(manual=false)))}
    @Test fun PC07U05Hash(){assertTrue(FinalAcceptanceRules.apk(c,c,c,c,false,1,2));assertFalse(FinalAcceptanceRules.apk(c,"b".repeat(64),c,c,false,1,2))}
    @Test fun PC07U06Certificate(){assertFalse(FinalAcceptanceRules.apk(c,c,c,"b".repeat(64),false,1,2))}
    @Test fun PC07U07Version(){assertFalse(FinalAcceptanceRules.apk(c,c,c,c,false,2,2));assertFalse(FinalAcceptanceRules.apk(c,c,c,c,true,1,2))}
    @Test fun PC07U08Evidence(){assertEquals(0,FinalAcceptanceRules.approved(c,evidence.map{it.copy(manual=false)}));assertEquals(9,FinalAcceptanceRules.approved(c,evidence.dropLast(1)+evidence.last().copy(evidenceRef="")));assertThrows(IllegalArgumentException::class.java){FinalAcceptanceRules.approved(c,listOf(evidence.first().copy(gate=11)))}}
}
