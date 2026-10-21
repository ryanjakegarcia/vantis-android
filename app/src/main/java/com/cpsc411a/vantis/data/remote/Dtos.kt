package com.cpsc411a.vantis.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * Wire shapes of vantisd's JSON API (internal/serve/api.go in OG-VantisServerManager).
 * Field names mirror the Go DTO json tags exactly; unknown keys are ignored.
 */

@Serializable
data class ServicesResponse(
    val services: List<ServiceDto> = emptyList(),
    val report: HealthReport = HealthReport()
)

@Serializable
data class ServiceDto(
    val name: String,
    val description: String = "",
    val unit: String = "",
    val scope: String = "",
    @SerialName("run_as") val runAs: String = "",
    val bind: String = "",
    val boot: String = "",
    val reload: String = "",
    val actions: List<String> = emptyList(),
    val allowed: List<String> = emptyList(),
    val status: String = "off",            // ok | off | loop | err
    @SerialName("status_text") val statusText: String = "",
    val state: StateDto = StateDto(),
    val health: HealthCheck = HealthCheck(),
    @SerialName("boot_drift") val bootDrift: String = "",
    val error: String = "",
    @SerialName("vram_mb") val vramMb: Int = 0,
    val admit: AdmitDto? = null
)

@Serializable
data class StateDto(
    val active: String = "",
    val enabled: String = "",
    val restarts: Int = 0,
    val since: String? = null,
    val running: Boolean = false
)

@Serializable
data class HealthCheck(
    val id: String = "",
    val status: String = "skip",           // pass | warn | fail | skip
    val summary: String = "",
    val detail: String = ""
)

@Serializable
data class HealthSummary(val pass: Int = 0, val warn: Int = 0, val fail: Int = 0, val skip: Int = 0)

@Serializable
data class HealthReport(
    val ok: Boolean = true,
    val summary: HealthSummary = HealthSummary(),
    val checks: List<HealthCheck> = emptyList()
)

@Serializable
data class AdmitDto(
    val blocked: Boolean = false,
    val unknown: Boolean = false,
    val reason: String = "",
    @SerialName("required_mb") val requiredMb: Int = 0,
    @SerialName("free_mb") val freeMb: Int = 0,
    @SerialName("reclaim_mb") val reclaimMb: Int = 0,
    val holders: List<String> = emptyList(),
    val yieldable: List<String> = emptyList()
)

@Serializable
data class GpuDto(
    val present: Boolean = false,
    val name: String = "",
    @SerialName("temp_c") val tempC: Int = 0,
    @SerialName("total_mb") val totalMb: Int = 0,
    @SerialName("used_mb") val usedMb: Int = 0,
    @SerialName("free_mb") val freeMb: Int = 0,
    @SerialName("used_pct") val usedPct: Int = 0,
    val holders: List<HolderDto> = emptyList(),
    @SerialName("unattributed_mb") val unattributedMb: Int = 0,
    val error: String = "",
    val at: String = ""
)

@Serializable
data class HolderDto(
    val who: String = "",
    val service: String = "",
    val unit: String = "",
    val process: String = "",
    val pid: Int = 0,
    @SerialName("used_mb") val usedMb: Int = 0,
    @SerialName("used_known") val usedKnown: Boolean = false
)

@Serializable
data class HostDto(
    val interfaces: List<IfaceDto> = emptyList(),
    val disks: List<DiskDto> = emptyList(),
    val exports: List<String> = emptyList(),
    @SerialName("exports_error") val exportsError: String = "",
    val firewall: FirewallDto = FirewallDto(),
    val gpu: GpuDto = GpuDto(),
    val problems: Int = 0
)

/** host.Iface is serialised with Go's default (capitalised) field names. */
@Serializable
data class IfaceDto(
    @SerialName("Name") val name: String = "",
    @SerialName("Up") val up: Boolean = false,
    @SerialName("Addrs") val addrs: List<String>? = null,
    @SerialName("Expect") val expect: String = "",
    @SerialName("Drift") val drift: String = ""
)

@Serializable
data class DiskDto(
    val path: String = "",
    @SerialName("total_gb") val totalGb: Double = 0.0,
    @SerialName("free_gb") val freeGb: Double = 0.0,
    @SerialName("used_pct") val usedPct: Int = 0,
    val unreachable: Boolean = false
)

@Serializable
data class FirewallDto(
    val readable: Boolean = false,
    val error: String = "",
    @SerialName("snapshot_age") val snapshotAge: String = "",
    val stale: Boolean = false,
    @SerialName("default_incoming") val defaultIncoming: String = "",
    @SerialName("default_known") val defaultKnown: Boolean = false,
    val drift: List<DriftDto> = emptyList(),
    val rules: Int = 0
)

@Serializable
data class DriftDto(val kind: String = "", val service: String = "", val detail: String = "")

@Serializable
data class LogsDto(val service: String = "", val lines: List<String> = emptyList())

@Serializable
data class MeDto(
    val principal: PrincipalDto = PrincipalDto(),
    val ip: String = "",
    val host: Boolean = false,
    val stream: Boolean = false
)

@Serializable
data class PrincipalDto(val name: String = "", val role: String = "", val source: String = "")

/** POST body for an action; `confirm = "vram"` overrides a blocked GPU admission. */
@Serializable
data class ActionBody(val confirm: String = "", val command: String = "")

/** 200 -> ok/message; 409 -> blocked/message/admit; other errors -> error. */
@Serializable
data class ActionResponse(
    val ok: Boolean = false,
    val message: String = "",
    val blocked: Boolean = false,
    val admit: AdmitDto? = null,
    val error: String = ""
)

@Serializable
data class ApiError(val error: String = "")
