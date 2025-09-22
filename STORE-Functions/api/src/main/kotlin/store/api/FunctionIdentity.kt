package store.api

class FunctionIdentity(
    val functionName: String,
    val version: String = "1",
    val environment: String = "STORE"
) : Identity by UrnIdentity(
    namespace = "function",
    parts = listOf(functionName, version, environment)
) {
    companion object {
        fun parse(urn: String): FunctionIdentity {
            val (ns, parts) = UrnIdentity.parse(urn)
            require(ns == "function") { "Expected 'function' namespace, got '$ns'" }
            require(parts.size == 3) { "FunctionIdentity requires 3 parts" }
            return FunctionIdentity(parts[0], parts[1], parts[2])
        }
    }
}