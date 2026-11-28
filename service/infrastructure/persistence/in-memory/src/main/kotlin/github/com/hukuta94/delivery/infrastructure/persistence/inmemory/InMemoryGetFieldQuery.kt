package github.com.hukuta94.delivery.infrastructure.persistence.inmemory

import github.com.hukuta94.delivery.core.application.query.common.LocationResponse
import github.com.hukuta94.delivery.core.application.query.field.FieldResponse
import github.com.hukuta94.delivery.core.application.query.field.GetFieldQuery
import github.com.hukuta94.delivery.core.domain.common.Location

/**
 * Answers with the coordinate bounds of a [Location], so it needs no storage.
 */
class InMemoryGetFieldQuery : GetFieldQuery {
    override fun execute() = FieldResponse(
        min = LocationResponse(
            x = Location.MIN_COORDINATE,
            y = Location.MIN_COORDINATE,
        ),
        max = LocationResponse(
            x = Location.MAX_COORDINATE,
            y = Location.MAX_COORDINATE,
        ),
    )
}
