package store.api

data class StoreFileRequest(
    val name: String,
    val content: ByteArray,
    val metadata: Map<String, String> = emptyMap(),
    val ttlSeconds: Int? = null,
    val tags: List<String> = emptyList(),
    val securityLevel: SecurityLevel? = null,
    val customIdentities: List<Identity>? = null,
    val version: Long? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as StoreFileRequest

        if (ttlSeconds != other.ttlSeconds) return false
        if (version != other.version) return false
        if (name != other.name) return false
        if (!content.contentEquals(other.content)) return false
        if (metadata != other.metadata) return false
        if (tags != other.tags) return false
        if (securityLevel != other.securityLevel) return false
        if (customIdentities != other.customIdentities) return false

        return true
    }

    override fun hashCode(): Int {
        var result = ttlSeconds ?: 0
        result = 31 * result + (version?.hashCode() ?: 0)
        result = 31 * result + name.hashCode()
        result = 31 * result + content.contentHashCode()
        result = 31 * result + metadata.hashCode()
        result = 31 * result + tags.hashCode()
        result = 31 * result + (securityLevel?.hashCode() ?: 0)
        result = 31 * result + (customIdentities?.hashCode() ?: 0)
        return result
    }


}