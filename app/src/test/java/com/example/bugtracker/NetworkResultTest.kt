package com.example.bugtracker

import com.example.bugtracker.data.remote.NetworkResult
import com.example.bugtracker.data.remote.safeApiCall
import kotlinx.coroutines.runBlocking
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException

/** The retry decision depends entirely on this classification, so it is pinned by tests. */
class NetworkResultTest {

    private fun error(code: Int): Response<String> = Response.error(code, "".toResponseBody(null))

    @Test fun successIsSuccess() = runBlocking {
        assertEquals(NetworkResult.Success("ok"), safeApiCall { Response.success("ok") })
    }

    @Test fun serverErrorIsTransient() = runBlocking {
        assertTrue(safeApiCall { error(503) } is NetworkResult.Transient)
    }

    @Test fun rateLimitIsTransient() = runBlocking {
        assertTrue(safeApiCall { error(429) } is NetworkResult.Transient)
    }

    @Test fun validationErrorIsPermanent() = runBlocking {
        assertTrue(safeApiCall { error(422) } is NetworkResult.Permanent)
    }

    @Test fun noConnectivityIsTransient() = runBlocking {
        assertTrue(safeApiCall<String> { throw IOException("offline") } is NetworkResult.Transient)
    }
}
