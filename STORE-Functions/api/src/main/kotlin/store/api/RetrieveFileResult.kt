package store.api

data class RetrieveFileResult(
    val name: String,
    val content: ByteArray? = null,
    val contentType: String? = null,
    val size: Long? = null,
    val success: Boolean,
    val errorMessage: String? = null,
    val version: Long? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as RetrieveFileResult

        if (size != other.size) return false
        if (success != other.success) return false
        if (version != other.version) return false
        if (name != other.name) return false
        if (!content.contentEquals(other.content)) return false
        if (contentType != other.contentType) return false
        if (errorMessage != other.errorMessage) return false

        return true
    }

    override fun hashCode(): Int {
        var result = size?.hashCode() ?: 0
        result = 31 * result + success.hashCode()
        result = 31 * result + (version?.hashCode() ?: 0)
        result = 31 * result + name.hashCode()
        result = 31 * result + (content?.contentHashCode() ?: 0)
        result = 31 * result + (contentType?.hashCode() ?: 0)
        result = 31 * result + (errorMessage?.hashCode() ?: 0)
        return result
    }


}