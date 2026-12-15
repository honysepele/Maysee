package com.honysepele.maysee

import org.json.JSONObject

/** Dilempar saat endpoint fitur belum ada di server (HTTP 404 atau 501). */
class NotActiveException : Exception("Fitur belum aktif di server")

sealed interface Feature<out T> {
    data object Loading : Feature<Nothing>
    data object NotActive : Feature<Nothing>
    data class Error(val message: String) : Feature<Nothing>
    data class Ready<T>(val data: T) : Feature<T>
}

data class DomainItem(
    val domain: String,
    val target: String,
    val status: String,
    val ssl: Boolean,
)

data class SiteItem(
    val name: String,
    val domain: String,
    val root: String,
    val running: Boolean,
)

data class HostingState(
    val domains: Feature<List<DomainItem>> = Feature.Loading,
    val sites: Feature<List<SiteItem>> = Feature.Loading,
    val busy: Boolean = false,
    val message: String? = null,
)

fun parseDomains(json: String): List<DomainItem> {
    val arr = JSONObject(json).optJSONArray("domains") ?: return emptyList()
    return (0 until arr.length()).map {
        val o = arr.getJSONObject(it)
        DomainItem(
            domain = o.optString("domain"),
            target = o.optString("target"),
            status = o.optString("status", "unknown"),
            ssl = o.optBoolean("ssl"),
        )
    }
}

fun parseSites(json: String): List<SiteItem> {
    val arr = JSONObject(json).optJSONArray("sites") ?: return emptyList()
    return (0 until arr.length()).map {
        val o = arr.getJSONObject(it)
        SiteItem(
            name = o.optString("name"),
            domain = o.optString("domain"),
            root = o.optString("root"),
            running = o.optBoolean("running"),
        )
    }
}
