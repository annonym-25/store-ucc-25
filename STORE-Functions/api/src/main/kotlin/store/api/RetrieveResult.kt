package store.api

data class RetrieveResult(
    val key: String,
    val data: ByteArray? = null,
    val provider: String? = null,
    val success: Boolean,
    val errorMessage: String? = null,
    val version: Long? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as RetrieveResult

        if (success != other.success) return false
        if (version != other.version) return false
        if (key != other.key) return false
        if (!data.contentEquals(other.data)) return false
        if (provider != other.provider) return false
        if (errorMessage != other.errorMessage) return false

        return true
    }

    override fun hashCode(): Int {
        var result = success.hashCode()
        result = 31 * result + (version?.hashCode() ?: 0)
        result = 31 * result + key.hashCode()
        result = 31 * result + (data?.contentHashCode() ?: 0)
        result = 31 * result + provider.hashCode()
        result = 31 * result + (errorMessage?.hashCode() ?: 0)
        return result
    }


}