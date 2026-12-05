package com.printium.consign.domain
import org.junit.Test
import org.junit.Assert.*
import com.printium.consign.data.Merchant
class MerchantRulesTest{
    @Test fun PC03U01Name(){assertEquals("Loja",MerchantRules.draft(MerchantDraft(" Loja ")).name);assertThrows(IllegalArgumentException::class.java){MerchantRules.draft(MerchantDraft("x".repeat(121)))}}
    @Test fun PC03U02Controls(){assertThrows(IllegalArgumentException::class.java){MerchantRules.draft(MerchantDraft("a\nb"))}}
    @Test fun PC03U03Contact(){assertEquals(200,MerchantRules.draft(MerchantDraft("x","a".repeat(200))).contact.length);assertThrows(IllegalArgumentException::class.java){MerchantRules.draft(MerchantDraft("x",address="a".repeat(201)))}}
    @Test fun PC03U04Day(){assertEquals(7,MerchantRules.day(7));assertThrows(IllegalArgumentException::class.java){MerchantRules.day(0)}}
    @Test fun PC03U05Default(){assertEquals(3000,MerchantRules.draft(MerchantDraft("x")).commissionBps)}
    @Test fun PC03U06Bps(){assertEquals(0,MerchantRules.commission(0));assertEquals(10000,MerchantRules.commission(10000));assertThrows(IllegalArgumentException::class.java){MerchantRules.commission(10001)}}
    @Test fun PC03U07Snapshot(){val m=Merchant("m","x","","",3000,1);MerchantRules.checkSnapshot(m,m);assertEquals(Failure.STALE_REVISION,assertThrows(RuleViolation::class.java){MerchantRules.checkSnapshot(m,m.copy(name="y"))}.failure)}
    @Test fun PC03U08Wildcard(){assertEquals("%\\%\\_%",MerchantRules.like("%_"))}
}
