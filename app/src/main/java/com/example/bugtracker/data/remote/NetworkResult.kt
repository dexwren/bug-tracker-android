package com.example.bugtracker.data.remote

import retrofit2.Response
import java.io.IOException

/**
 * Generic wrapper so every call site handles the same three outcomes.
 * Transient = worth retrying later; Permanent = retrying will not help.
 */
sealed class NetworkResult<out T> {
    data class Success<T>(val data: T) : NetworkResult<T>()
    data class Transient(val reason: String) : NetworkResult<Nothing>()
    data class Permanent(val code: Int, val reason: String) : NetworkResult<Nothing>()
}

suspend fun <T> safeApiCall(call: suspend () -> Response<T>): NetworkResult<T?> =
    try {
        val response = call()
        when {
            response.isSuccessful -> NetworkResult.Success(response.body())
            response.code() == 408 || response.code() == 429 || response.code() >= 500 ->
                NetworkResult.Transient("HTTP ${response.code()}")
            else -> NetworkResult.Permanent(response.code(), "HTTP ${response.code()}")
        }
    } catch (e: IOException) {          // no connectivity, DNS failure, timeout
        NetworkResult.Transient(e.javaClass.simpleName)
    }
