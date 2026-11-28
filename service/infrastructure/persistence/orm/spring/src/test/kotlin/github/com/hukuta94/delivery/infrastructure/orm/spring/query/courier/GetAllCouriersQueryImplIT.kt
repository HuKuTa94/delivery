package github.com.hukuta94.delivery.infrastructure.orm.spring.query.courier

import github.com.hukuta94.delivery.core.application.query.common.LocationResponse
import github.com.hukuta94.delivery.core.application.query.courier.CourierResponse
import github.com.hukuta94.delivery.core.domain.aggregate.courier.CourierStatus
import github.com.hukuta94.delivery.core.domain.aggregate.courier.Transport
import github.com.hukuta94.delivery.core.domain.aggregate.courier.busyCourier
import github.com.hukuta94.delivery.core.domain.aggregate.courier.freeCourier
import github.com.hukuta94.delivery.core.domain.common.location
import github.com.hukuta94.delivery.infrastructure.orm.spring.integration.SpringJpaIntegrationSpec
import github.com.hukuta94.delivery.infrastructure.orm.spring.model.converter.LocationConverter
import github.com.hukuta94.delivery.infrastructure.orm.spring.repository.domain.CourierJpaRepository
import github.com.hukuta94.delivery.infrastructure.orm.spring.repository.domain.OrmCourierRepositoryAdapter
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate

internal class GetAllCouriersQueryImplIT : SpringJpaIntegrationSpec() {
    init {
        val courierAdapter = OrmCourierRepositoryAdapter(context.getBean(CourierJpaRepository::class.java))
        val sut = GetAllCouriersQueryImpl(
            jdbcTemplate = context.getBean(NamedParameterJdbcTemplate::class.java),
            locationConverter = LocationConverter(),
        )

        "returns free and busy couriers with their status" {
            // Given
            val free = freeCourier(
                location = location(2, 3),
                transport = Transport.BICYCLE,
            )
            val busy = busyCourier(
                location = location(4, 5),
                transport = Transport.CAR,
            )
            courierAdapter.add(free)
            courierAdapter.add(busy)

            // When
            val response = sut.execute()

            // Then
            response.couriers shouldContainExactlyInAnyOrder listOf(
                CourierResponse(
                    id = free.id,
                    name = free.name.value,
                    location = LocationResponse(2, 3),
                    transportId = Transport.BICYCLE.id,
                    status = CourierStatus.FREE.name,
                ),
                CourierResponse(
                    id = busy.id,
                    name = busy.name.value,
                    location = LocationResponse(4, 5),
                    transportId = Transport.CAR.id,
                    status = CourierStatus.BUSY.name,
                ),
            )
        }
    }
}
