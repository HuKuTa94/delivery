package github.com.hukuta94.delivery.frontend.api

import github.com.hukuta94.delivery.frontend.model.Courier
import github.com.hukuta94.delivery.frontend.model.Field
import github.com.hukuta94.delivery.frontend.model.Location
import github.com.hukuta94.delivery.frontend.model.Order
import kotlinx.browser.window
import org.w3c.fetch.RequestInit
import org.w3c.fetch.Response
import kotlin.js.Promise

private const val BUSY_STATUS = "BUSY"

/**
 * The HTTP API of delivery on the origin of the page, which proxies `/api/` to the app.
 * A request fails when the API is unreachable or answers with an error status.
 */
object DeliveryApi {
    fun field(): Promise<Field> = getJson<FieldDto>("/api/v1/field/")
        .then(FieldDto::toField)

    fun couriers(): Promise<List<Courier>> = getJson<Array<CourierDto>>("/api/v1/couriers/all/")
        .then { couriers ->
            couriers.map(CourierDto::toCourier)
        }

    fun activeOrders(): Promise<List<Order>> = getJson<Array<OrderDto>>("/api/v1/orders/active/")
        .then { orders ->
            orders.map(OrderDto::toOrder)
        }

    /**
     * Asks the app to create an order. The app accepts it at once and creates it a moment later, so the order shows
     * up on the field with a poll after that.
     */
    fun createOrder(): Promise<Unit> = send(
        method = "POST",
        path = "/api/v1/orders/",
    ).then { }

    private fun <T> getJson(path: String): Promise<T> = send(
        method = "GET",
        path = path,
    )
        .then { response -> response.json() }
        .then { json -> json.unsafeCast<T>() }

    private fun send(
        method: String,
        path: String,
    ): Promise<Response> = window
        .fetch(path, RequestInit(method = method))
        .then { response ->
            check(response.ok) { "$method $path answered ${response.status}" }
            response
        }
}

// The JSON of the API responses, read as is. Fields the page doesn't use are left out

private external interface FieldDto {
    val min: LocationDto
    val max: LocationDto
}

private fun FieldDto.toField() = Field(
    min = min.toLocation(),
    max = max.toLocation(),
)

private external interface CourierDto {
    val id: String
    val location: LocationDto

    /**
     * `FREE` or `BUSY`.
     */
    val status: String
}

private fun CourierDto.toCourier() = Courier(
    id = id,
    location = location.toLocation(),
    busy = status == BUSY_STATUS,
)

private external interface OrderDto {
    val id: String
    val location: LocationDto
}

private fun OrderDto.toOrder() = Order(
    id = id,
    location = location.toLocation(),
)

private external interface LocationDto {
    val x: Int
    val y: Int
}

private fun LocationDto.toLocation() = Location(
    x = x,
    y = y,
)
