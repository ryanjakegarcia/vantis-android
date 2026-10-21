package com.cpsc411a.vantis.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * vantisd over HTTP. Implemented by Retrofit against a real server, and by
 * [DemoVantisApi] with canned data so the app works with no network at all.
 */
interface VantisApi {

    /**
     * The HTML login form. Success is a 303 redirect carrying the
     * `vantisd_session` cookie; 401 = wrong password; 429 = locked out.
     * Redirect following is disabled on the client so the cookie is visible.
     */
    @FormUrlEncoded
    @POST("login")
    suspend fun login(
        @Field("user") user: String,
        @Field("password") password: String,
        @Field("next") next: String = "/services"
    ): Response<Unit>

    @POST("logout")
    suspend fun logout(): Response<Unit>

    @GET("api/me")
    suspend fun me(): MeDto

    @GET("api/services")
    suspend fun services(): ServicesResponse

    @GET("api/services/{name}")
    suspend fun service(@Path("name") name: String): ServiceDto

    @GET("api/services/{name}/logs")
    suspend fun logs(@Path("name") name: String, @Query("n") lines: Int = 100): LogsDto

    @GET("api/host")
    suspend fun host(): HostDto

    @GET("api/gpu")
    suspend fun gpu(): GpuDto

    @POST("api/services/{name}/{action}")
    suspend fun action(
        @Path("name") name: String,
        @Path("action") action: String,
        @Body body: ActionBody = ActionBody()
    ): Response<ActionResponse>
}
