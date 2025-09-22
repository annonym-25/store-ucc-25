package store

import store.api.SecurityLevel
import store.api.StoreMap
import store.api.getOrDefault
import store.binding.quarkus.DefaultSecurityLevel
import io.quarkus.funqy.Context
import io.quarkus.funqy.Funq
import io.quarkus.funqy.knative.events.CloudEvent
import io.quarkus.funqy.knative.events.CloudEventMapping
import io.quarkus.runtime.annotations.RegisterForReflection
import jakarta.inject.Inject
import kotlinx.serialization.Serializable
import org.slf4j.Logger
import org.slf4j.LoggerFactory

class EnrichCartStep {

    companion object {
        val log: Logger = LoggerFactory.getLogger(this::class.java.name)
        private const val CART_PREFIX = "cart:"
        private const val METADATA_PREFIX = "metadata:"
    }

    @Inject
    @DefaultSecurityLevel(SecurityLevel.WORKFLOW)
    lateinit var map: StoreMap

    @Funq
    @CloudEventMapping(trigger = "*", responseType = "enriched")
    fun enrich(input: CartUpdateRequest, @Context cloudEvent: CloudEvent<Any>): CartUpdateRequest {
        log.info("Enriching cart for user '{}': {}", input.userId, cloudEvent)

        val cartKey = "$CART_PREFIX${input.userId}"
        val metadataKey = "$METADATA_PREFIX${input.userId}"

        val cart = map.getOrDefault<ShoppingCart>(cartKey, ShoppingCart())
        val totalItems = cart.items.values.sum()

        val estimate = when {
            totalItems == 0 -> "N/A"
            totalItems <= 3 -> "2–3 days"
            totalItems <= 10 -> "4–5 days"
            else -> "7-10 days"
        }

        val metadata = CartMetadata(deliveryEstimate = estimate)
        map.put(metadataKey, metadata)

        log.info("Stored metadata for '{}': {}", input.userId, metadata)

        return input
    }
}

@Serializable
@RegisterForReflection
data class ShoppingCart(
    val items: MutableMap<String, Int> = mutableMapOf(),
)

@Serializable
@RegisterForReflection
data class CartMetadata(
    var deliveryEstimate: String? = null,
)

data class CartUpdateRequest(
    val userId: String,
    val itemName: String,
    val quantity: Int
)