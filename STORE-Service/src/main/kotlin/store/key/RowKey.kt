package store.key

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class RowKey(val table: String, val rowKey: String) : Key {
    override fun encoded(): String {
        return "${encode(table)}:${encode(rowKey)}"
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.toString())

    override fun toString(): String {
        return "RowPermissionKey(table='$table', rowKey='$rowKey')"
    }
}