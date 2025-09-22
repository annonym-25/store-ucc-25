package store.auth

import jakarta.enterprise.context.ApplicationScoped

private const val WORKFLOW_START = "urn:workflow:"

private const val FUNCTION_START = "urn:function:"

@ApplicationScoped
class SimpleInclusionAuthChecker : AuthChecker {

    override fun canStore(
        callerIdentities: List<String>,
        securityLevel: SecurityLevel
    ): Boolean {
        return when (securityLevel) {
            SecurityLevel.PUBLIC -> true
            SecurityLevel.FUNCTION -> callerIdentities.any { it.startsWith(FUNCTION_START) }
            SecurityLevel.WORKFLOW -> callerIdentities.any { it.startsWith(WORKFLOW_START) }
            SecurityLevel.WORKFLOW_EXECUTION -> callerIdentities.any { it.startsWith(WORKFLOW_START) }
            else -> callerIdentities.isNotEmpty()
        }
    }

    override fun canUpdate(
        callerIdentities: List<String>,
        existingSecurityLevel: SecurityLevel,
        existingIdentities: List<String>
    ): Boolean {
        return when (existingSecurityLevel) {
            SecurityLevel.PUBLIC -> true
            SecurityLevel.CUSTOM -> callerIdentities.any { it in existingIdentities }

            SecurityLevel.FUNCTION -> {
                val callerFunctionIds = callerIdentities.filter { it.startsWith(FUNCTION_START) }.toSet()
                existingIdentities.any { it in callerFunctionIds }
            }

            SecurityLevel.WORKFLOW_EXECUTION -> {
                val callerWorkflowIds = callerIdentities.filter { it.startsWith(WORKFLOW_START) }.toSet()
                existingIdentities.any { it in callerWorkflowIds }
            }

            SecurityLevel.WORKFLOW -> {
                val callerPrefixes = callerIdentities
                    .mapNotNull { extractWorkflowPrefix(it) }
                    .toSet()
                val existingPrefixes = existingIdentities
                    .mapNotNull { extractWorkflowPrefix(it) }
                    .toSet()
                callerPrefixes.any { it in existingPrefixes }
            }
        }
    }

    override fun canRetrieve(
        callerIdentities: List<String>,
        existingSecurityLevel: SecurityLevel,
        existingIdentities: List<String>
    ): Boolean {
        return canUpdate(callerIdentities, existingSecurityLevel, existingIdentities)
    }

    private fun extractWorkflowPrefix(identity: String): String? {
        if (!identity.startsWith(WORKFLOW_START)) return null

        val secondColon = identity.indexOf(':', startIndex = 13)
        return if (secondColon != -1) identity.substring(0, secondColon) else null
    }
}