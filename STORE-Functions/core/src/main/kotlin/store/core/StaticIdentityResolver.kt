package store.core

import store.api.Identity
import store.api.IdentityResolver

/**
 * Always resolves the same identity, can be used for testing
 */
class StaticIdentityResolver(val identities: List<Identity>) : IdentityResolver {
    override fun getIdentity(): List<Identity> {
        return identities
    }
}