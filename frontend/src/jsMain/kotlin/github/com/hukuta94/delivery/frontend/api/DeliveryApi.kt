package github.com.hukuta94.delivery.frontend.api

import github.com.hukuta94.delivery.frontend.model.Courier
import github.com.hukuta94.delivery.frontend.model.Field
import github.com.hukuta94.delivery.frontend.model.Location
import github.com.hukuta94.delivery.frontend.model.Order
import kotlinx.browser.window
import kotlinx.coroutines.await
import org.w3c.fetch.RequestInit
import org.w3c.fetch.Response

private const val BUSY_STATUS = "BUSY"

/**
 * HTTP API of the app, proxied via `/api/` of the page origin.
 * A request fails if the API is unreachable or answers with an error status.
 */
object DeliveryApi {
    suspend fun field(): Field = getJson<FieldDto>("/api/v1/field/").toField()

    suspend fun couriers(): List<Courier> = getJson<Array<CourierDto>>("/api/v1/couriers/all/")
        .map(CourierDto::toCourier)

    suspend fun activeOrders(): List<Order> = getJson<Array<OrderDto>>("/api/v1/orders/active/")
        .map(OrderDto::toOrder)

    /** The app creates the order asynchronously, it shows up with a later poll. */
    suspend fun createOrder() {
        send(
            method = "POST",
            path = "/api/v1/orders/",
        )
    }

    private suspend fun <T> getJson(path: String): T = send(
        method = "GET",
        path = path,
    )
        .json()
        .await()
        .unsafeCast<T>()

    private suspend fun send(
        method: String,
        path: String,
    ): Response {
        val response = window.fetch(path, RequestInit(method = method)).await()
        check(response.ok) { "$method $path answered ${response.status}" }
        return response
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

    /** `FREE` or `BUSY`. */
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
