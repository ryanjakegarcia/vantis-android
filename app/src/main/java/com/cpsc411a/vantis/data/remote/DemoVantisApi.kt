package com.cpsc411a.vantis.data.remote

import kotlinx.coroutines.delay
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.Response
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

/**
 * In-memory stand-in for vantisd so the app can be demonstrated with no
 * WireGuard tunnel. Shapes and names mirror the real fleet; actions mutate
 * state so start/stop visibly work.
 */
class DemoVantisApi : VantisApi {

    private val gpuTotalMb = 8192
    private val services = linkedMapOf<String, ServiceDto>()

    init {
        fun svc(
            name: String, desc: String, status: String, actions: List<String>,
            scope: String = "system", boot: String = "on-demand", vram: Int = 0,
            health: HealthCheck = HealthCheck(name, "skip", "not running"),
            restarts: Int = 0, sinceHours: Long = 0
        ) {
            val running = status == "ok" || status == "loop"
            services[name] = ServiceDto(
                name = name, description = desc, unit = "$name.service", scope = scope,
                boot = boot, actions = actions, allowed = actions, status = status,
                statusText = when (status) {
                    "ok" -> "running"; "loop" -> "restarting"; "err" -> "failed"; else -> "stopped"
                },
                state = StateDto(
                    active = if (running) "active" else "inactive",
                    enabled = if (boot == "enabled") "enabled" else "disabled",
                    restarts = restarts,
                    since = if (running) OffsetDateTime.now().minusHours(sinceHours).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME) else null,
                    running = running
                ),
                health = health, vramMb = vram
            )
        }
        val std = listOf("start", "stop", "restart", "logs")
        svc("caddy", "Reverse proxy and TLS for *.vantis.nexus", "ok", std, boot = "enabled",
            health = HealthCheck("caddy", "pass", "port 443 open"), sinceHours = 190)
        svc("vantisd", "This dashboard", "ok", listOf("logs"), scope = "user", boot = "enabled",
            health = HealthCheck("vantisd", "pass", "port 9090 open"), sinceHours = 190)
        svc("jellyfin", "Media server", "ok", std, boot = "enabled",
            health = HealthCheck("jellyfin", "pass", "port 8096 open"), sinceHours = 72)
        svc("valheim", "Dedicated Valheim server for friends", "ok", std,
            health = HealthCheck("valheim", "skip", "no health check declared"), sinceHours = 5)
        svc("terraria", "Terraria server (console-driven)", "off", std + "console")
        svc("tmodloader", "Modded Terraria", "off", std)
        svc("showdown-server", "Local Pokémon Showdown ladder", "ok", std,
            health = HealthCheck("showdown-server", "pass", "port 8100 open"), sinceHours = 30)
        svc("showdown-client", "Showdown web client", "ok", std,
            health = HealthCheck("showdown-client", "pass", "port 8101 open"), sinceHours = 30)
        svc("kakuna", "Gen 3 OU search bot", "off", std, scope = "user", vram = 1024)
        svc("qwen", "Local LLM inference (needs the GPU)", "off", std, vram = 5000)
        svc("colibri", "Speech-to-text worker", "off", std, scope = "user", vram = 5540)
        svc("steno-worker", "Transcription queue worker", "loop", std, boot = "enabled", vram = 3000,
            health = HealthCheck("steno-worker", "fail", "restart loop (4 in 10m)", "exit status 1"), restarts = 4, sinceHours = 0)
        svc("uptime-kuma", "Status page", "ok", std, boot = "enabled",
            health = HealthCheck("uptime-kuma", "pass", "port 3001 open"), sinceHours = 190)
        svc("matrix", "Matrix homeserver", "ok", std + "reload", boot = "enabled",
            health = HealthCheck("matrix", "pass", "up (200)"), sinceHours = 190)
        svc("vantis-mediamtx", "WebRTC livestream", "err", std,
            health = HealthCheck("vantis-mediamtx", "fail", "port 8889 closed"))
        svc("nfs-server", "NFS exports for the main box", "ok", listOf("restart", "logs"), boot = "enabled",
            health = HealthCheck("nfs-server", "pass", "port 2049 open"), sinceHours = 190)
        svc("wireguard", "VPN overlay (wg0)", "ok", listOf("start", "restart", "logs"), boot = "enabled",
            health = HealthCheck("wireguard", "skip", "no health check declared"), sinceHours = 190)
    }

    private fun usedVram(): Int = 217 + services.values.filter { it.state.running }.sumOf { it.vramMb }

    private fun report(): HealthReport {
        val checks = services.values.map { it.health }
        return HealthReport(
            ok = checks.none { it.status == "fail" },
            summary = HealthSummary(
                pass = checks.count { it.status == "pass" },
                warn = checks.count { it.status == "warn" },
                fail = checks.count { it.status == "fail" },
                skip = checks.count { it.status == "skip" }
            ),
            checks = checks
        )
    }

    override suspend fun login(user: String, password: String, next: String): Response<Unit> {
        delay(300)
        return Response.success(Unit)
    }

    override suspend fun logout(): Response<Unit> = Response.success(Unit)

    override suspend fun me(): MeDto = MeDto(PrincipalDto("demo", "admin", "demo"), "10.99.0.2", host = true, stream = true)

    override suspend fun services(): ServicesResponse {
        delay(350)
        return ServicesResponse(services.values.toList(), report())
    }

    override suspend fun service(name: String): ServiceDto {
        delay(200)
        val s = services[name] ?: throw retrofit2.HttpException(
            Response.error<ServiceDto>(404, """{"error":"no such service"}""".toResponseBody(JSON))
        )
        return if (s.vramMb > 0) s.copy(admit = admitFor(s)) else s
    }

    private fun admitFor(s: ServiceDto): AdmitDto {
        val free = (gpuTotalMb - usedVram()).coerceAtLeast(0)
        val blocked = !s.state.running && s.vramMb > free
        val holders = services.values.filter { it.state.running && it.vramMb > 0 }.map { "${it.name} (${it.vramMb} MB)" }
        return AdmitDto(
            blocked = blocked,
            reason = if (blocked) "needs ${s.vramMb} MB but only $free MB free" else "fits: $free MB free",
            requiredMb = s.vramMb, freeMb = free, holders = holders,
            yieldable = services.values.filter { it.state.running && it.vramMb > 0 && it.boot != "enabled" }.map { it.name }
        )
    }

    override suspend fun logs(name: String, lines: Int): LogsDto {
        delay(250)
        val now = OffsetDateTime.now()
        val fmt = DateTimeFormatter.ISO_OFFSET_DATE_TIME
        val out = (lines.coerceAtMost(60) downTo 1).map { i ->
            val t = now.minusMinutes(i * 7L).format(fmt)
            when (i % 5) {
                0 -> "$t Vantis $name[2715198]: level=INFO msg=\"health check\" result=pass"
                1 -> "$t Vantis $name[2715198]: accepted connection from 10.99.0.4"
                2 -> "$t Vantis $name[2715198]: level=INFO msg=\"audit action\" principal=demo decision=allow action=restart"
                3 -> "$t Vantis $name[2715198]: tick: 0 errors, 12 requests"
                else -> "$t Vantis $name[2715198]: listening on :9090"
            }
        }
        return LogsDto(name, out)
    }

    override suspend fun host(): HostDto {
        delay(300)
        return HostDto(
            interfaces = listOf(
                IfaceDto("eno2", true, listOf("192.168.1.2/24", "10.10.10.2/24"), "10.10.10.0/24", ""),
                IfaceDto("wlo1", false, null, "192.168.1.0/24", "expected on 192.168.1.0/24 but the interface is down"),
                IfaceDto("wg0", true, listOf("10.99.0.1/24"), "", "")
            ),
            disks = listOf(
                DiskDto("/", 456.3, 79.1, 82),
                DiskDto("/srv/Archive-4TB/Media", 1832.7, 1488.3, 18),
                DiskDto("/srv/Archive-4TB/Uploads", 97.9, 97.8, 0),
                DiskDto("/srv/Intel-500/models", 0.0, 0.0, 0, unreachable = true)
            ),
            exports = listOf("/srv/Archive-4TB 10.10.10.0/24(rw,sync)"),
            firewall = FirewallDto(
                readable = true, snapshotAge = "4m", stale = false, defaultIncoming = "deny", defaultKnown = true,
                drift = listOf(DriftDto("missing", "terraria", "no allow rule for 7777/tcp from 10.99.0.0/24")),
                rules = 41
            ),
            gpu = gpu(),
            problems = 2
        )
    }

    override suspend fun gpu(): GpuDto {
        val used = usedVram().coerceAtMost(gpuTotalMb)
        val holders = buildList {
            add(HolderDto("gnome-remote-desktop", "gnome-remote-desktop", "gnome-remote-desktop.service", "gnome-remote-desktop-daemon", 2591, 114, true))
            services.values.filter { it.state.running && it.vramMb > 0 }.forEach {
                add(HolderDto(it.name, it.name, it.unit, it.name, 4000 + it.name.length, it.vramMb, true))
            }
        }
        return GpuDto(
            present = true, name = "NVIDIA GeForce RTX 2080", tempC = 39 + used / 400,
            totalMb = gpuTotalMb, usedMb = used, freeMb = gpuTotalMb - used, usedPct = used * 100 / gpuTotalMb,
            holders = holders, unattributedMb = 103,
            at = OffsetDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
        )
    }

    override suspend fun action(name: String, action: String, body: ActionBody): Response<ActionResponse> {
        delay(500)
        val s = services[name] ?: return Response.error(404, """{"error":"no such service"}""".toResponseBody(JSON))
        if (action !in s.allowed) return Response.error(403, """{"error":"$action not permitted"}""".toResponseBody(JSON))
        val wantsRunning = action == "start" || action == "restart"
        if (wantsRunning && s.vramMb > 0 && body.confirm != "vram") {
            val admit = admitFor(s)
            if (admit.blocked) {
                val json = vantisJson.encodeToString(
                    ActionResponse.serializer(),
                    ActionResponse(blocked = true, message = "GPU admission blocked: ${admit.reason}", admit = admit)
                )
                return Response.error(409, json.toResponseBody(JSON))
            }
        }
        val running = when (action) { "start", "restart", "reload" -> true; "stop" -> false; else -> s.state.running }
        services[name] = s.copy(
            status = if (running) "ok" else "off",
            statusText = if (running) "running" else "stopped",
            state = s.state.copy(
                active = if (running) "active" else "inactive",
                running = running,
                restarts = if (action == "restart") s.state.restarts + 1 else s.state.restarts,
                since = if (running) OffsetDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME) else null
            ),
            health = if (running) HealthCheck(name, "pass", "port open") else HealthCheck(name, "skip", "not running")
        )
        return Response.success(ActionResponse(ok = true, message = "$action $name: ok"))
    }

    private companion object {
        val JSON = "application/json".toMediaType()
    }
}
