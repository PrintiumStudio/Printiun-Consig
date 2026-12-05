package com.printium.consign.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.ColumnInfo

@Entity(tableName="photos", indices=[Index(value=["relativePath"], unique=true)])
data class Photo(@PrimaryKey val id: String, val relativePath: String, val mime: String, val sha256: String)

@Entity(tableName="products", foreignKeys=[ForeignKey(entity=Photo::class, parentColumns=["id"], childColumns=["photoId"], onDelete=ForeignKey.RESTRICT)], indices=[Index(value=["skuNormalized"], unique=true), Index(value=["photoId"])])
data class Product(@PrimaryKey val id: String, val skuNormalized: String, val name: String, val category: String, val variant: String, val photoId: String?, val priceCents: Long, val costCents: Long?, val active: Boolean = true, val reorderPointQty: Long? = null, @ColumnInfo(defaultValue="0") val catalogRevision: Long = 0)

@Entity(tableName="merchants")
data class Merchant(@PrimaryKey val id: String, val name: String, val contact: String, val address: String, val commissionBps: Int, val visitDay: Int, val active: Boolean = true)

@Entity(tableName="stands", foreignKeys=[ForeignKey(entity=Merchant::class, parentColumns=["id"], childColumns=["merchantId"], onDelete=ForeignKey.RESTRICT)], indices=[Index(value=["normalizedCode"], unique=true), Index(value=["merchantId"])])
data class Stand(@PrimaryKey val id: String, val merchantId: String, val normalizedCode: String, val capacity: Long, val installedDate: String, val active: Boolean = true)

@Entity(tableName="locations", foreignKeys=[ForeignKey(entity=Stand::class, parentColumns=["id"], childColumns=["standId"], onDelete=ForeignKey.RESTRICT)], indices=[Index(value=["standId"], unique=true)])
data class Location(@PrimaryKey val id: String, val type: String, val standId: String?)

@Entity(tableName="stock_movements", foreignKeys=[ForeignKey(entity=Product::class, parentColumns=["id"], childColumns=["productId"], onDelete=ForeignKey.RESTRICT),
    ForeignKey(entity=Location::class, parentColumns=["id"], childColumns=["fromLocationId"], onDelete=ForeignKey.RESTRICT),
    ForeignKey(entity=Location::class, parentColumns=["id"], childColumns=["toLocationId"], onDelete=ForeignKey.RESTRICT),
    ForeignKey(entity=StockMovement::class, parentColumns=["id"], childColumns=["reversalOf"], onDelete=ForeignKey.RESTRICT)], indices=[Index(value=["eventId"], unique=true), Index(value=["reversalOf"], unique=true), Index(value=["referenceId"]), Index(value=["productId"]), Index(value=["fromLocationId"]), Index(value=["toLocationId"])])
data class StockMovement(@PrimaryKey val id: String, val eventId: String, val productId: String, val fromLocationId: String?, val toLocationId: String?, val qty: Long, val type: String, val occurredAt: Long, val referenceId: String, val reason: String, val reversalOf: String? = null)

@Entity(tableName="stock_balances", primaryKeys=["locationId","productId"], foreignKeys=[ForeignKey(entity=Location::class, parentColumns=["id"], childColumns=["locationId"], onDelete=ForeignKey.RESTRICT),
    ForeignKey(entity=Product::class, parentColumns=["id"], childColumns=["productId"], onDelete=ForeignKey.RESTRICT)], indices=[Index(value=["productId"])])
data class StockBalance(val locationId: String, val productId: String, val qty: Long)

@Entity(tableName="visits", foreignKeys=[ForeignKey(entity=Stand::class, parentColumns=["id"], childColumns=["standId"], onDelete=ForeignKey.RESTRICT)], indices=[Index(value=["standId","periodStart","periodEnd"])])
data class Visit(@PrimaryKey val id: String, val standId: String, val periodStart: String, val periodEnd: String, val status: String, val createdAt: Long, val stockRevision: Long, @ColumnInfo(defaultValue="0") val draftRevision: Long = 0, @ColumnInfo(defaultValue="0") val draftTaxCents: Long = 0)

@Entity(tableName="count_lines", primaryKeys=["visitId","productId"], foreignKeys=[ForeignKey(entity=Visit::class, parentColumns=["id"], childColumns=["visitId"], onDelete=ForeignKey.RESTRICT),
    ForeignKey(entity=Product::class, parentColumns=["id"], childColumns=["productId"], onDelete=ForeignKey.RESTRICT)], indices=[Index(value=["productId"])])
data class CountLine(val visitId: String, val productId: String, val expectedQty: Long, val countedQty: Long, val soldQty: Long, val lostQty: Long, val damagedQty: Long, val returnedQty: Long, val unresolvedQty: Long, @ColumnInfo(defaultValue="0") val draftDiscountCents: Long = 0)

@Entity(tableName="settlements", foreignKeys=[ForeignKey(entity=Visit::class, parentColumns=["id"], childColumns=["visitId"], onDelete=ForeignKey.RESTRICT)], indices=[Index(value=["visitId"], unique=true)])
data class Settlement(@PrimaryKey val id: String, val visitId: String, val periodStart: String, val periodEnd: String, val commissionBps: Int, val grossCents: Long, val adjustmentCents: Long, val taxCents: Long, val commissionCents: Long, val printiumDueCents: Long, val status: String, val confirmedAt: Long, val merchantNameSnapshot: String? = null, val standCodeSnapshot: String? = null)

@Entity(tableName="sale_lines", foreignKeys=[ForeignKey(entity=Settlement::class, parentColumns=["id"], childColumns=["settlementId"], onDelete=ForeignKey.RESTRICT),
    ForeignKey(entity=Product::class, parentColumns=["id"], childColumns=["productId"], onDelete=ForeignKey.RESTRICT)], indices=[Index(value=["settlementId","productId"], unique=true)])
data class SaleLine(@PrimaryKey val id: String, val settlementId: String, val productId: String, val skuSnapshot: String, val nameSnapshot: String, val qty: Long, val priceCents: Long, val costCents: Long?, val discountCents: Long, val netCents: Long)

@Entity(tableName="payments", foreignKeys=[ForeignKey(entity=Settlement::class, parentColumns=["id"], childColumns=["settlementId"], onDelete=ForeignKey.RESTRICT),
    ForeignKey(entity=Payment::class, parentColumns=["id"], childColumns=["reversalOf"], onDelete=ForeignKey.RESTRICT)], indices=[Index(value=["reversalOf"], unique=true), Index(value=["settlementId"])])
data class Payment(@PrimaryKey val id: String, val settlementId: String, val amountCents: Long, val method: String, val paidAt: Long, val reference: String, val reversalOf: String? = null)

@Entity(tableName="audit_events", indices=[Index(value=["operationId"], unique=true)])
data class AuditEvent(@PrimaryKey val id: String, val operationId: String, val entity: String, val action: String, val timestamp: Long, val reason: String, val requestDigest: String, val resultRef: String)

@Entity(tableName="settings")
data class Settings(@PrimaryKey val id: Int = 1, val schemaVersion: Int = 3, val locale: String = "pt-BR", val timezone: String = "America/New_York", val defaultCommissionBps: Int = 3000, val currency: String = "USD", val backupEnabled: Boolean = false)
