package store.auth

import jakarta.enterprise.context.ApplicationScoped
import jakarta.inject.Inject
import store.key.Key

@ApplicationScoped
class SimpleAuthorizationService @Inject constructor(
    private val permissionStore: PermissionStore,
    private val authChecker: AuthChecker
) {

    fun checkStore(
        key: Key,
        callerIdentities: List<String>,
        requestedSecurityLevel: SecurityLevel,
        requestedIdentities: List<String>
    ) {
        val encKey = key.encoded()
        //TODO add sound synchronization
        val existing = permissionStore.get(encKey)

        if (existing != null) {
            if (!authChecker.canUpdate(callerIdentities, existing.securityLevel, existing.identities)) {
                throw SecurityException("Not authorized to update existing resource at $key")
            }
            //TODO do we allow updating securityLevel and identities?
        } else {
            if (!authChecker.canStore(requestedIdentities, requestedSecurityLevel)) {
                var message = "Not authorized to store new resource at $key"
                if (requestedSecurityLevel == SecurityLevel.WORKFLOW_EXECUTION) {
                    message += ". Maybe prefixing the name with the workflow execution id fixes the problem."
                }
                throw SecurityException(message)
            }
            //TODO is that good here?
            permissionStore.put(encKey, StoredPermissions(requestedSecurityLevel, requestedIdentities))
        }
    }

    fun checkRetrieve(
        key: Key,
        callerIdentities: List<String>
    ) {
        //TODO add sound synchronization
        val existing = permissionStore.get(key.encoded())
            ?: throw IllegalStateException("No permissions stored for key: $key")

        if (!authChecker.canRetrieve(callerIdentities, existing.securityLevel, existing.identities)) {
            throw SecurityException("Not authorized to retrieve resource at $key")
        }
    }
}