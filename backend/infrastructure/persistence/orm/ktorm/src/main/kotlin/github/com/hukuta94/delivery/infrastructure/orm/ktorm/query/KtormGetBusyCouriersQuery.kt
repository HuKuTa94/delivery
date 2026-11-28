package github.com.hukuta94.delivery.infrastructure.orm.ktorm.query

import github.com.hukuta94.delivery.core.application.query.courier.GetBusyCouriersQuery
import github.com.hukuta94.delivery.core.application.query.courier.GetCouriersResponse
import org.ktorm.database.Database
import org.ktorm.dsl.map

class KtormGetBusyCouriersQuery(
    private val database: Database,
) : GetBusyCouriersQuery {

    override fun execute(): GetCouriersResponse {
        val couriers = database.selectCouriers()
            .map { row -> row.toCourierResponse() }
        return GetCouriersResponse(couriers)
    }
}
