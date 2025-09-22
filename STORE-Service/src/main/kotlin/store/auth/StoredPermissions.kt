package store.auth

import io.quarkus.runtime.annotations.RegisterForReflection

@RegisterForReflection
data class StoredPermissions(
    val securityLevel: SecurityLevel,
    val identities: List<String> = emptyList()
)