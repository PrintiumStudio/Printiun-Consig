package com.printium.consign.domain

enum class Failure {
    INVALID_INPUT, DUPLICATE_CONFLICT, INSUFFICIENT_STOCK, CAPACITY,
    UNRESOLVED_COUNT, CLOSED_VISIT, CANCEL_BLOCKED, STORAGE_FAILURE, NOT_FOUND, STALE_REVISION, INVALID_MEDIA, OPEN_VISIT, EXCESS_CONFIRMATION, PLANNING_LIMIT
}
// Maintenance failures use STORAGE_FAILURE to preserve existing result contracts.
class RuleViolation(val failure: Failure) : IllegalArgumentException(failure.name)
sealed interface OperationResult {
    data class Success(val reference: String, val replayed: Boolean = false) : OperationResult
    data class Rejected(val failure: Failure) : OperationResult
}

/** A replay is successful, but never a second mutation. */
val OperationResult.accepted: Boolean get() = this is OperationResult.Success
