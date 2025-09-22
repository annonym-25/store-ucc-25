package store.auth

import io.vertx.core.json.JsonArray
import java.util.*

fun parseCallerIdentities(header: String?): List<String> {
    if (header == null || !header.startsWith("StoreIdentity ")) return emptyList()
    val encoded = header.removePrefix("StoreIdentity ").trim()
    val decodedJson = String(Base64.getDecoder().decode(encoded), Charsets.UTF_8)
    return JsonArray(decodedJson).list.map { it.toString() }
}

enum class SecurityLevel {
    PUBLIC, FUNCTION, WORKFLOW, WORKFLOW_EXECUTION, CUSTOM
}

fun parseCustomIdentities(input: String?): List<String> {
    if (input.isNullOrBlank()) return emptyList()
    return JsonArray(input).list.map { it.toString() }
}
