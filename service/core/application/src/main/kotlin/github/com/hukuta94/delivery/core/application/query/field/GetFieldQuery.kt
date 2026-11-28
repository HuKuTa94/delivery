package github.com.hukuta94.delivery.core.application.query.field

import github.com.hukuta94.delivery.core.application.query.Query
import github.com.hukuta94.delivery.core.application.query.common.LocationResponse

/**
 * The field couriers and orders are on.
 */
interface GetFieldQuery : Query {
    fun execute(): FieldResponse
}

/**
 * Every location of the field is between [min] and [max] on both axes, the bounds included.
 */
data class FieldResponse(
    val min: LocationResponse,
    val max: LocationResponse,
)
