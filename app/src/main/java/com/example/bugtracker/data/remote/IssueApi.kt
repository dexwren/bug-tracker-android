package com.example.bugtracker.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/** Wire format. Timestamps are epoch milliseconds (UTC). */
data class IssueDto(
    val id: Long? = null,
    val title: String,
    val description: String,
    val priority: String,
    val status: String,
    val createdAt: Long,
    val updatedAt: Long,
    val deleted: Boolean = false
)

interface IssueApi {
    /** Pull: everything changed on the server since the last successful sync (tombstones included). */
    @GET("issues")
    suspend fun getChangedSince(@Query("updatedSince") since: Long): Response<List<IssueDto>>

    /**
     * The client UUID is sent as an idempotency key: if a POST reached the server but the
     * response was lost (timeout), the retried POST returns the same ticket instead of a copy.
     */
    @POST("issues")
    suspend fun create(
        @Header("Idempotency-Key") clientId: String,
        @Body issue: IssueDto
    ): Response<IssueDto>

    @PUT("issues/{id}")
    suspend fun update(@Path("id") id: Long, @Body issue: IssueDto): Response<IssueDto>

    @DELETE("issues/{id}")
    suspend fun delete(@Path("id") id: Long): Response<Unit>
}
