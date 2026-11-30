package com.smamove.android.core.network

/**
 * Sealed hierarchy representing asynchronous API operations in the UI and repository layers.
 */
sealed interface NetworkResult<out T> {

    data class Success<out T>(
        val data: T,
        val message: String = ""
    ) : NetworkResult<T>

    data class Error(
        val message: String,
        val statusCode: Int? = null,
        val throwable: Throwable? = null
    ) : NetworkResult<Nothing>

    data object Loading : NetworkResult<Nothing>

    val isSuccess: Boolean
        get() = this is Success

    val isError: Boolean
        get() = this is Error

    val isLoading: Boolean
        get() = this is Loading

    fun getOrNull(): T? = when (this) {
        is Success -> data
        else -> null
    }
}
