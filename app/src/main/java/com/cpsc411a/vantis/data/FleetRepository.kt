package com.cpsc411a.vantis.data

import com.cpsc411a.vantis.data.local.ServiceDao
import com.cpsc411a.vantis.data.local.ServiceEntity
import com.cpsc411a.vantis.data.remote.ActionBody
import com.cpsc411a.vantis.data.remote.ActionResponse
import com.cpsc411a.vantis.data.remote.AdmitDto
import com.cpsc411a.vantis.data.remote.ApiError
import com.cpsc411a.vantis.data.remote.DemoVantisApi
import com.cpsc411a.vantis.data.remote.HealthReport
import com.cpsc411a.vantis.data.remote.HostDto
import com.cpsc411a.vantis.data.remote.ServiceDto
import com.cpsc411a.vantis.data.remote.VantisApi
import com.cpsc411a.vantis.data.remote.VantisApiFactory
import com.cpsc411a.vantis.data.remote.vantisJson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import retrofit2.HttpException
import java.io.IOException
import javax.net.ssl.SSLException

/** Why a network call failed, in terms the UI can phrase. */
sealed interface FleetError {
    data object Unauthorized : FleetError
    data object Forbidden : FleetError
    data class Unreachable(val detail: String) : FleetError
    data class Http(val code: Int, val message: String) : FleetError
}

sealed interface LoginResult {
    data object Success : LoginResult
    data object WrongPassword : LoginResult
    data class LockedOut(val message: String) : LoginResult
    data class Failed(val error: FleetError) : LoginResult
}

sealed interface ActionResult {
    data class Done(val message: String) : ActionResult
    data class Blocked(val message: String, val admit: AdmitDto?) : ActionResult
    data class Failed(val error: FleetError) : ActionResult
}

/**
 * The one door the UI uses for fleet data. Remote (Retrofit or demo) for
 * freshness, Room for the last-seen snapshot, DataStore for which server
 * and session to use. Rebuilds the API client whenever those settings change.
 */
class FleetRepository(
    private val settingsRepository: SettingsRepository,
    private val dao: ServiceDao,
    scope: CoroutineScope
) {
    @Volatile private var settings = Settings()
    @Volatile private var api: VantisApi = VantisApiFactory.create(Settings.DEFAULT_BASE_URL) { null }
    @Volatile private var apiKey: String = ""
    private val demoApi: VantisApi by lazy { DemoVantisApi() }

    private val _sessionExpired = MutableStateFlow(false)
    /** Flipped when the server answers 401 to a signed-in caller. */
    val sessionExpired: StateFlow<Boolean> = _sessionExpired.asStateFlow()

    init {
        settingsRepository.settings
            .onEach { s ->
                settings = s
                val key = "${s.baseUrl}|${s.demoMode}"
                if (key != apiKey) {
                    apiKey = key
                    api = if (s.demoMode) demoApi
                    else VantisApiFactory.create(s.baseUrl) { settings.session.takeIf { it.isNotBlank() } }
                    _sessionExpired.value = false
                }
            }
            .launchIn(scope)
    }

    // ---- cache -------------------------------------------------------------

    val cachedServices: Flow<List<ServiceEntity>> = dao.observeAll()
    val lastFetch: Flow<Long?> = dao.observeLastFetch()
    fun cachedService(name: String): Flow<ServiceEntity?> = dao.observe(name)

    // ---- auth --------------------------------------------------------------

    suspend fun login(baseUrl: String, user: String, password: String): LoginResult {
        val url = VantisApiFactory.normalise(baseUrl)
        val fresh = VantisApiFactory.create(url) { null }
        return try {
            val resp = fresh.login(user, password)
            when (resp.code()) {
                303, 302, 200 -> {
                    val cookie = resp.headers().values("Set-Cookie")
                        .firstOrNull { it.startsWith(VantisApiFactory.SESSION_COOKIE + "=") }
                        ?.substringAfter('=')?.substringBefore(';')
                    if (cookie.isNullOrBlank()) {
                        LoginResult.Failed(FleetError.Http(resp.code(), "server did not return a session cookie"))
                    } else {
                        dao.clear()
                        settingsRepository.saveSession(url, user, cookie)
                        LoginResult.Success
                    }
                }
                401 -> LoginResult.WrongPassword
                429 -> LoginResult.LockedOut("Too many wrong passwords. Try again in a few minutes.")
                404 -> LoginResult.Failed(FleetError.Http(404, "no admin account on this server (run `vantisd set-password`)"))
                else -> LoginResult.Failed(FleetError.Http(resp.code(), resp.message()))
            }
        } catch (e: Exception) {
            LoginResult.Failed(e.toFleetError())
        }
    }

    suspend fun enterDemoMode() {
        dao.clear()
        settingsRepository.setDemoMode(true)
    }

    suspend fun signOut() {
        if (!settings.demoMode) runCatching { api.logout() }
        dao.clear()
        settingsRepository.clearSession()
    }

    // ---- fleet -------------------------------------------------------------

    /** Pulls the service list, writes it to Room, returns the health report. */
    suspend fun refreshServices(): Result<HealthReport> = guard {
        val resp = api.services()
        val now = System.currentTimeMillis()
        val entities = resp.services.map { it.toEntity(now) }
        dao.upsertAll(entities)
        dao.deleteAllExcept(entities.map { it.name })
        resp.report
    }

    suspend fun fetchService(name: String): Result<ServiceDto> = guard {
        val dto = api.service(name)
        dao.upsert(dto.toEntity(System.currentTimeMillis()))
        dto
    }

    suspend fun fetchLogs(name: String, lines: Int = settings.logLines): Result<List<String>> =
        guard { api.logs(name, lines).lines }

    suspend fun fetchHost(): Result<HostDto> = guard { api.host() }

    suspend fun runAction(name: String, action: String, confirmVram: Boolean = false): ActionResult {
        return try {
            val resp = api.action(name, action, ActionBody(confirm = if (confirmVram) "vram" else ""))
            if (resp.isSuccessful) {
                ActionResult.Done(resp.body()?.message ?: "$action $name: ok")
            } else {
                val raw = resp.errorBody()?.string().orEmpty()
                val parsed = runCatching { vantisJson.decodeFromString(ActionResponse.serializer(), raw) }.getOrNull()
                when {
                    resp.code() == 409 && parsed?.blocked == true -> ActionResult.Blocked(parsed.message, parsed.admit)
                    resp.code() == 401 -> { _sessionExpired.value = true; ActionResult.Failed(FleetError.Unauthorized) }
                    resp.code() == 403 -> ActionResult.Failed(FleetError.Forbidden)
                    else -> ActionResult.Failed(FleetError.Http(resp.code(), parsed?.error?.ifBlank { null } ?: resp.message()))
                }
            }
        } catch (e: Exception) {
            ActionResult.Failed(e.toFleetError())
        }
    }

    // ---- helpers -----------------------------------------------------------

    private suspend fun <T> guard(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: Exception) {
        val err = e.toFleetError()
        if (err == FleetError.Unauthorized) _sessionExpired.value = true
        Result.failure(FleetException(err))
    }

    private fun Exception.toFleetError(): FleetError = when (this) {
        is HttpException -> when (code()) {
            401 -> FleetError.Unauthorized
            403 -> FleetError.Forbidden
            else -> {
                val body = response()?.errorBody()?.string().orEmpty()
                val msg = runCatching { vantisJson.decodeFromString(ApiError.serializer(), body).error }
                    .getOrNull()?.ifBlank { null } ?: message()
                FleetError.Http(code(), msg)
            }
        }
        is SSLException -> FleetError.Unreachable("TLS handshake failed: ${message ?: "certificate problem"}")
        is IOException -> FleetError.Unreachable(message ?: "network error")
        else -> FleetError.Unreachable(message ?: javaClass.simpleName)
    }
}

class FleetException(val error: FleetError) : Exception(error.toString())

/** Pull the [FleetError] back out of a failed [Result]. */
fun Throwable.asFleetError(): FleetError =
    (this as? FleetException)?.error ?: FleetError.Unreachable(message ?: "unknown error")

fun FleetError.describe(): String = when (this) {
    FleetError.Unauthorized -> "Session expired. Sign in again."
    FleetError.Forbidden -> "Not permitted for this account."
    is FleetError.Unreachable -> "Can't reach the server: $detail"
    is FleetError.Http -> "Server error $code: $message"
}

private fun ServiceDto.toEntity(now: Long) = ServiceEntity(
    name = name, description = description, unit = unit, scope = scope, boot = boot,
    status = status, statusText = statusText,
    active = state.active, enabled = state.enabled, restarts = state.restarts,
    since = state.since, running = state.running,
    healthStatus = health.status, healthSummary = health.summary, healthDetail = health.detail,
    bootDrift = bootDrift, error = error, vramMb = vramMb,
    actions = actions.joinToString(","), allowed = allowed.joinToString(","),
    fetchedAt = now
)
