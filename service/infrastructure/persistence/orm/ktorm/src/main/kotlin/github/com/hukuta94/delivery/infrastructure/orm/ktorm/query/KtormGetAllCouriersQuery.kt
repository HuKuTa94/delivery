package github.com.hukuta94.delivery.infrastructure.orm.ktorm.query

import github.com.hukuta94.delivery.core.application.query.courier.GetAllCouriersQuery
import github.com.hukuta94.delivery.core.application.query.courier.GetCouriersResponse
import org.ktorm.database.Database
import org.ktorm.dsl.map

class KtormGetAllCouriersQuery(private val database: Database) : GetAllCouriersQuery {

    override fun execute() = GetCouriersResponse(
        couriers = database.selectCouriers().map { row ->
            row.toCourierResponse()
        },
    )
}
