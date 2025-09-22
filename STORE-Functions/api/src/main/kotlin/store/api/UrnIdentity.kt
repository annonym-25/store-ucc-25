package store.api

import java.net.URLDecoder
import java.net.URLEncoder

/**
 * A base class for URN-style identities.
 * Example output: urn:function:storefile:1.2.0:prod
 */
class UrnIdentity(
    private val namespace: String,
    private val parts: List<String>
) : Identity {

    override fun value(): String {
        val encodedParts = parts.map { it.encodePart() }
        return "urn:$namespace:${encodedParts.joinToString(":")}"
    }

    private fun String.encodePart(): String {
        return URLEncoder.encode(this, "UTF-8")
    }

    override fun toString(): String = value()

    companion object {
        fun parse(urn: String): Pair<String, List<String>> {
            require(urn.startsWith("urn:")) { "URN must start with 'urn:'" }
            val tokens = urn.removePrefix("urn:").split(":")
            require(tokens.size >= 2) { "URN must have a namespace and at least one part" }
            val namespace = tokens[0]
            val parts = tokens.drop(1).map { it.decodePart() }
            return namespace to parts
        }

        private fun String.decodePart(): String =
            URLDecoder.decode(this, "UTF-8")
    }
}