package github.com.hukuta94.delivery.infrastructure.persistence.inmemory

import github.com.hukuta94.delivery.core.application.query.common.LocationResponse
import github.com.hukuta94.delivery.core.domain.common.maxLocation
import github.com.hukuta94.delivery.core.domain.common.minLocation
import io.kotest.assertions.assertSoftly
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

internal class InMemoryGetFieldQueryTest : StringSpec({

    val sut = InMemoryGetFieldQuery()

    "field spans from the smallest to the largest valid location" {
        // Given
        val smallest = minLocation()
        val largest = maxLocation()

        // When
        val field = sut.execute()

        // Then
        assertSoftly {
            field.min shouldBe LocationResponse(
                x = smallest.x,
                y = smallest.y,
            )
            field.max shouldBe LocationResponse(
                x = largest.x,
                y = largest.y,
            )
        }
    }
})
