package com.cpsc411a.vantis.data.remote

import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/** Lenient JSON: vantisd may add fields; we must not break when it does. */
val vantisJson: Json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    explicitNulls = false
}

/**
 * Builds a Retrofit [VantisApi] for a base URL, attaching the session cookie
 * supplied by [sessionProvider] to every request.
 */
object VantisApiFactory {

    const val SESSION_COOKIE = "vantisd_session"

    fun create(baseUrl: String, sessionProvider: () -> String?): VantisApi {
        val cookieInterceptor = Interceptor { chain ->
            val session = sessionProvider()
            val request = if (session.isNullOrBlank()) {
                chain.request()
            } else {
                chain.request().newBuilder()
                    .header("Cookie", "$SESSION_COOKIE=$session")
                    .build()
            }
            chain.proceed(request)
        }
        val logging = HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC }
        val client = OkHttpClient.Builder()
            // /login answers with a 303; we need to see it (and its Set-Cookie).
            .followRedirects(false)
            .followSslRedirects(false)
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .addInterceptor(cookieInterceptor)
            .addInterceptor(logging)
            .build()
        return Retrofit.Builder()
            .baseUrl(normalise(baseUrl))
            .client(client)
            .addConverterFactory(vantisJson.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(VantisApi::class.java)
    }

    /** Retrofit insists on a trailing slash and a scheme. */
    fun normalise(url: String): String {
        var u = url.trim()
        if (!u.startsWith("http://") && !u.startsWith("https://")) u = "https://$u"
        if (!u.endsWith("/")) u += "/"
        return u
    }
}
