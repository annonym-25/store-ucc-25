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

class ApplyUpdatesStep {

    companion object {
        val log: Logger = LoggerFactory.getLogger(this::class.java.name)
        private const val CART_PREFIX = "cart:"
    }

    @Inject
    @DefaultSecurityLevel(SecurityLevel.WORKFLOW)
    lateinit var map: StoreMap

    @Funq
    @CloudEventMapping(trigger = "*", responseType = "updated")
    fun applyUpdates(input: CartUpdateRequest, @Context cloudEvent: CloudEvent<Any>): CartUpdateRequest {
        log.info("Received event: $cloudEvent")

        val key = "$CART_PREFIX${input.userId}"
        val cart = map.getOrDefault<ShoppingCart>(key, ShoppingCart())
        when (input.quantity) {
            0 -> {
                cart.items.remove(input.itemName)
                log.info("Removed '{}' from cart '{}'", input.itemName, input.userId)
            }

            else -> {
                cart.items[input.itemName] = input.quantity
                log.info("Set '{}' quantity to {} in cart '{}'", input.itemName, input.quantity, input.userId)
            }
        }
        map.put(key, cart)
        return input
    }
}

@Serializable
@RegisterForReflection
data class ShoppingCart(
    val items: MutableMap<String, Int> = mutableMapOf(),
)

data class CartUpdateRequest(
    val userId: String,
    val itemName: String,
    val quantity: Int
)