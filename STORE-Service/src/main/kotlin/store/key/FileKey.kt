package store.key

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class FileKey(val name: String) : Key {
    override fun encoded(): String {
        return encode(name)
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.toString())

    override fun toString(): String {
        return "FilePermissionKey(name='$name')"
    }
}