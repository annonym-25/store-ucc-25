package store.auth

interface AuthChecker {

    /**
     * Can the caller store something with the given permissions (i.e., create)?
     */
    fun canStore(
        callerIdentities: List<String>,
        securityLevel: SecurityLevel
    ): Boolean

    /**
     * Can the caller update an existing resource with its stored permissions?
     */
    fun canUpdate(
        callerIdentities: List<String>,
        existingSecurityLevel: SecurityLevel,
        existingIdentities: List<String>
    ): Boolean

    /**
     * Can the caller retrieve an existing resource with its stored permissions?
     */
    fun canRetrieve(
        callerIdentities: List<String>,
        existingSecurityLevel: SecurityLevel,
        existingIdentities: List<String>
    ): Boolean
}