package com.gastosph.app.domain.usecase

/** Explicit outcome for domain write operations that enforce business rules. */
sealed interface DomainResult<out T> {
    data class Success<T>(val value: T) : DomainResult<T>
    data class Failure(val message: String) : DomainResult<Nothing>
}
