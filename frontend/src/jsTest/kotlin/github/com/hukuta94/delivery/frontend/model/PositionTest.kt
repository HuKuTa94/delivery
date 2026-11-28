package github.com.hukuta94.delivery.frontend.model

import kotlin.test.Test
import kotlin.test.assertEquals

class PositionTest {

    @Test
    fun `way along the grid starts where the courier set off`() {
        // When
        val point = Position(2.0, 3.0).alongGridTo(
            to = Position(5.0, 4.0),
            distance = 0.0,
        )

        // Then
        assertEquals(Position(2.0, 3.0), point)
    }

    @Test
    fun `courier goes along y first`() {
        // When
        val point = Position(2.0, 3.0).alongGridTo(
            to = Position(5.0, 4.0),
            distance = 0.5,
        )

        // Then
        assertEquals(Position(2.0, 3.5), point)
    }

    @Test
    fun `courier goes along x after the whole way along y`() {
        // When
        val point = Position(2.0, 3.0).alongGridTo(
            to = Position(5.0, 4.0),
            distance = 2.0,
        )

        // Then
        assertEquals(Position(3.0, 4.0), point)
    }

    @Test
    fun `courier goes back along both axes the same way`() {
        // When
        val point = Position(5.0, 4.0).alongGridTo(
            to = Position(2.0, 3.0),
            distance = 2.0,
        )

        // Then
        assertEquals(Position(4.0, 3.0), point)
    }

    @Test
    fun `way along the grid ends at the location of the courier`() {
        // When
        val point = Position(2.0, 3.0).alongGridTo(
            to = Position(5.0, 4.0),
            distance = 4.0,
        )

        // Then
        assertEquals(Position(5.0, 4.0), point)
    }
}
