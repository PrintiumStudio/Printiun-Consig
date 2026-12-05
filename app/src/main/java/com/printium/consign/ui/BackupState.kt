package com.printium.consign.ui
import com.printium.consign.domain.*
data class BackupState(val busy:Boolean=false,val stage:String="Pronto",val receipt:BackupReceipt?=null,val review:RestoreReview?=null,val safetyVerified:Boolean=false,val recoveryRequired:Boolean=false,val message:String?=null,val lastVerified:VerifiedBackup?=null)
