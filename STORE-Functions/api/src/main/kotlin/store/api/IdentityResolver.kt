package store.api

/**
 * This name might be misleading but is kept in lack of a better one. If you find a better name, please change this
 *
 * For security and traceability we need to determine who a function/service is.
 * This has multiple levels. e.g. individual identity and a workflow identity.
 *
 * Ideally the identities are cryptographically secured (signed) tokens, for simplicity a plain-text implementation is also allowed.
 */
interface IdentityResolver {

    fun getIdentity(): List<Identity>

}