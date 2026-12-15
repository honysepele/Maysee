package com.honysepele.maysee

import org.json.JSONObject

data class RamInfo(val totalMb: Long, val usedMb: Long, val freeMb: Long, val availMb: Long) {
    val percent: Double get() = if (totalMb > 0) usedMb * 100.0 / totalMb else 0.0
}

data class DiskInfo(val totalMb: Long, val usedMb: Long, val freeMb: Long, val percent: Double) {
    val available: Boolean get() = totalMb > 0
}

data class ServerStatus(
    val hostname: String,
    val user: String,
    val lanIp: String,
    val cpuPercent: Double,
    val ram: RamInfo,
    val disk: DiskInfo,
    val services: List<Pair<String, Boolean>>,
    val ssh: String,
    val tunnelUrl: String,
    val webLocal: String,
    val uptimeS: Long,
    val uplinkType: String,
    val uplinkInterface: String,
    val internetGateway: Boolean,
    val tunnelMode: String,
    val tunnelNote: String,
)

/** Parse respons GET /api/status. Nilai angka bisa berupa string ("0.0"), org.json menanganinya. */
fun parseStatus(json: String): ServerStatus {
    val o = JSONObject(json)
    val ram = o.optJSONObject("ram") ?: JSONObject()
    val disk = o.optJSONObject("disk") ?: JSONObject()
    val net = o.optJSONObject("net") ?: JSONObject()
    val svc = o.optJSONObject("services") ?: JSONObject()
    val uplink = o.optJSONObject("uplink") ?: JSONObject()

    val services = svc.keys().asSequence().toList().sorted().map { it to svc.optBoolean(it) }

    return ServerStatus(
        hostname = o.optString("hostname"),
        user = o.optString("user"),
        lanIp = net.optString("lan_ip"),
        cpuPercent = o.optDouble("cpu_percent", 0.0),
        ram = RamInfo(
            totalMb = ram.optLong("total_mb"),
            usedMb = ram.optLong("used_mb"),
            freeMb = ram.optLong("free_mb"),
            availMb = ram.optLong("avail_mb"),
        ),
        disk = DiskInfo(
            totalMb = disk.optLong("total_mb"),
            usedMb = disk.optLong("used_mb"),
            freeMb = disk.optLong("free_mb"),
            percent = disk.optDouble("percent", 0.0),
        ),
        services = services,
        ssh = o.optString("ssh"),
        tunnelUrl = o.optString("tunnel_url"),
        webLocal = o.optString("web_local"),
        uptimeS = o.optLong("uptime_s"),
        uplinkType = uplink.optString("type", "unknown"),
        uplinkInterface = uplink.optString("interface", "-"),
        internetGateway = o.optBoolean("internet_gateway", false),
        tunnelMode = o.optString("tunnel_mode", "unknown"),
        tunnelNote = o.optString("tunnel_note", "Status gateway belum tersedia."),
    )
}
