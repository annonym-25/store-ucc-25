package store.api

data class StoreRequest(
    val key: String,
    val data: ByteArray,
    val securityLevel: SecurityLevel? = null,
    val customIdentities: List<Identity>? = null,
    val version: Long? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as StoreRequest

        if (version != other.version) return false
        if (key != other.key) return false
        if (!data.contentEquals(other.data)) return false
        if (securityLevel != other.securityLevel) return false
        if (customIdentities != other.customIdentities) return false

        return true
    }

    override fun hashCode(): Int {
        var result = version?.hashCode() ?: 0
        result = 31 * result + key.hashCode()
        result = 31 * result + data.contentHashCode()
        result = 31 * result + (securityLevel?.hashCode() ?: 0)
        result = 31 * result + (customIdentities?.hashCode() ?: 0)
        return result
    }


}