package com.printium.consign.domain

data class BackupColumn(val name:String,val integer:Boolean,val nullable:Boolean)
data class BackupTable(val name:String,val columns:List<BackupColumn>,val primaryKey:List<String>,val selfReversal:Boolean=false)
data class BackupEntry(val name:String,val count:Long,val bytes:Long,val hash:String)
data class BackupManifest(val id:String,val createdAt:Long,val schemaHash:String,val tables:List<BackupEntry>,val photos:List<BackupEntry>,val digest:String)
data class RestoreReview(val backupId:String,val createdAt:Long,val currentDigest:String,val incomingDigest:String,val currentCounts:Map<String,Long>,val incomingCounts:Map<String,Long>,val currentPhotos:Int,val incomingPhotos:Int,val differences:Map<String,RestoreDelta> = emptyMap())
data class RestoreMarker(val id:String,val before:String,val after:String)
data class BackupReceipt(val id:String,val digest:String,val bytes:Long,val verified:Boolean)

data class RestoreDelta(val added:Long,val removed:Long,val changed:Long,val unchanged:Long)
data class VerifiedBackup(val id:String,val digest:String,val verifiedAt:Long)
