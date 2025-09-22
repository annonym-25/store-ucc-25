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

class RecordAnalyticsStep {

    companion object {
        val log: Logger = LoggerFactory.getLogger(this::class.java.name)
        private const val ANALYTICS_PREFIX = "analytics"
        private const val CART_PREFIX = "cart"
    }

    @Inject
    @DefaultSecurityLevel(SecurityLevel.WORKFLOW)
    lateinit var map: StoreMap

    @Funq
    @CloudEventMapping(trigger = "*", responseType = "analyzed")
    fun record(input: CartUpdateRequest, @Context cloudEvent: CloudEvent<Any>): CartUpdateRequest {
        log.info("Received event: $cloudEvent")

        val cartKey = "$CART_PREFIX${input.userId}"
        val analyticsKey = "$ANALYTICS_PREFIX${input.userId}"

        val cart = map.getOrDefault<ShoppingCart>(cartKey, ShoppingCart())
        val analytics = map.getOrDefault<AnalyticsSummary>(analyticsKey, AnalyticsSummary())

        val currentQty = cart.items[input.itemName] ?: 0
        val newQty = input.quantity
        val delta = when {
            newQty == 0 && currentQty > 0 -> -currentQty
            newQty == currentQty -> 0
            else -> newQty - currentQty
        }

        log.info("Delta for item '{}': {}", input.itemName, delta)
        analytics.totalInteractions += 1
        val previousAvg = analytics.averageItemsAdded
        val n = analytics.totalInteractions
        analytics.averageItemsAdded = previousAvg + ((delta - previousAvg) / n)

        map.put(analyticsKey, analytics)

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

@Serializable
@RegisterForReflection
data class AnalyticsSummary(
    var totalInteractions: Int = 0,
    var averageItemsAdded: Double = 0.0,
)