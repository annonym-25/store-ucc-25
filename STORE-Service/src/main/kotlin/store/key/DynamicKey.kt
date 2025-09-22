package store.key

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

class DynamicKey(private val key: String) : Key {
    override fun encoded(): String {
        return encode("${prefix()}.$key")
    }

    fun prefix() = "dynamic"

    fun key() = key

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.toString())

    override fun toString(): String {
        return "DynamicKey(prefix='${prefix()}', key='$key')"
    }
}