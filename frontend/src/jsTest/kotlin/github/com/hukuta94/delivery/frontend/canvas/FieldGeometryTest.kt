package github.com.hukuta94.delivery.frontend.canvas

import github.com.hukuta94.delivery.frontend.model.Field
import github.com.hukuta94.delivery.frontend.model.Location
import github.com.hukuta94.delivery.frontend.model.Position
import kotlin.test.Test
import kotlin.test.assertEquals

class FieldGeometryTest {

    @Test
    fun `smallest location of the field is in the top left corner of the canvas`() {
        // Given
        val sut = FieldGeometry(
            field = field(cells = 10),
            width = 500.0,
            height = 500.0,
        )

        // When
        val center = sut.centerOf(Position(1.0, 1.0))

        // Then
        assertEquals(Point(25.0, 25.0), center)
    }

    @Test
    fun `largest location of a field of 10 cells is in the bottom right corner of the canvas`() {
        // Given
        val sut = FieldGeometry(
            field = field(cells = 10),
            width = 500.0,
            height = 500.0,
        )

        // When
        val center = sut.centerOf(Position(10.0, 10.0))

        // Then
        assertEquals(Point(475.0, 475.0), center)
    }

    @Test
    fun `largest location of a field of 20 cells is in the bottom right corner of the canvas`() {
        // Given
        val sut = FieldGeometry(
            field = field(cells = 20),
            width = 500.0,
            height = 500.0,
        )

        // When
        val center = sut.centerOf(Position(20.0, 20.0))

        // Then
        assertEquals(Point(487.5, 487.5), center)
    }

    @Test
    fun `location further along y is drawn lower on the canvas`() {
        // Given
        val sut = FieldGeometry(
            field = field(cells = 10),
            width = 500.0,
            height = 500.0,
        )

        // When
        val center = sut.centerOf(Position(1.0, 2.0))

        // Then
        assertEquals(Point(25.0, 75.0), center)
    }

    @Test
    fun `cells stay square on a canvas wider than high`() {
        // Given
        val sut = FieldGeometry(
            field = field(cells = 10),
            width = 800.0,
            height = 500.0,
        )

        // When
        val center = sut.centerOf(Position(10.0, 10.0))

        // Then
        assertEquals(Point(475.0, 475.0), center)
    }

    private fun field(cells: Int) = Field(
        min = Location(1, 1),
        max = Location(cells, cells),
    )
}
