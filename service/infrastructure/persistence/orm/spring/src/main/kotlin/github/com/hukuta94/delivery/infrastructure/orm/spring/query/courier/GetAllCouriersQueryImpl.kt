package github.com.hukuta94.delivery.infrastructure.orm.spring.query.courier

import github.com.hukuta94.delivery.core.application.query.courier.CourierResponse
import github.com.hukuta94.delivery.core.application.query.courier.GetAllCouriersQuery
import github.com.hukuta94.delivery.core.application.query.courier.GetCouriersResponse
import github.com.hukuta94.delivery.infrastructure.orm.commons.Couriers.TABLE_NAME
import github.com.hukuta94.delivery.infrastructure.orm.spring.model.converter.LocationConverter
import github.com.hukuta94.delivery.infrastructure.orm.spring.query.AbstractQuery
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import java.sql.ResultSet

class GetAllCouriersQueryImpl(
    private val jdbcTemplate: NamedParameterJdbcTemplate,
    private val locationConverter: LocationConverter,
) : AbstractQuery<CourierResponse>(), GetAllCouriersQuery {

    override fun execute() = GetCouriersResponse(
        couriers = jdbcTemplate.query(SQL) { rs, _ ->
            mapRowToResponseDto(rs)
        },
    )

    override fun mapRowToResponseDto(rs: ResultSet): CourierResponse = rs.toCourierResponse(locationConverter)

    companion object {
        private val SQL = """
            SELECT *
            FROM $TABLE_NAME
        """.trimIndent()
    }
}
