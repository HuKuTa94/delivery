package github.com.hukuta94.delivery.frontend.motion

import github.com.hukuta94.delivery.frontend.model.Courier
import github.com.hukuta94.delivery.frontend.model.Field
import github.com.hukuta94.delivery.frontend.model.Location
import github.com.hukuta94.delivery.frontend.model.Order
import github.com.hukuta94.delivery.frontend.model.Position
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FieldStateTest {

    private val sut = FieldState(
        Field(
            min = Location(1, 1),
            max = Location(10, 10),
        ),
    )

    @Test
    fun `courier new to a poll stands at its location`() {
        // Given
        pollCourier(
            location = Location(2, 3),
            now = 0.0,
        )

        // When
        val courier = courierAt(0.5 * COURIER_MOVE_MS)

        // Then
        assertEquals(Position(2.0, 3.0), courier.position)
    }

    @Test
    fun `courier that moved is halfway to its new location along the grid after half of a move`() {
        // Given
        pollCourier(
            location = Location(2, 3),
            now = 0.0,
        )
        pollCourier(
            location = Location(5, 4),
            now = COURIER_MOVE_MS,
        )

        // When
        val courier = courierAt(1.5 * COURIER_MOVE_MS)

        // Then
        assertEquals(Position(3.0, 4.0), courier.position)
    }

    @Test
    fun `courier stays at its new location once it gets there`() {
        // Given
        pollCourier(
            location = Location(2, 3),
            now = 0.0,
        )
        pollCourier(
            location = Location(4, 3),
            now = COURIER_MOVE_MS,
        )

        // When
        val courier = courierAt(3 * COURIER_MOVE_MS)

        // Then
        assertEquals(Position(4.0, 3.0), courier.position)
    }

    @Test
    fun `courier found again at the same location keeps on its way`() {
        // Given
        pollCourier(
            location = Location(2, 3),
            now = 0.0,
        )
        pollCourier(
            location = Location(4, 3),
            now = COURIER_MOVE_MS,
        )
        pollCourier(
            location = Location(4, 3),
            now = 1.5 * COURIER_MOVE_MS,
        )

        // When
        val courier = courierAt(1.75 * COURIER_MOVE_MS)

        // Then
        assertEquals(Position(3.5, 3.0), courier.position)
    }

    @Test
    fun `courier found further on before it gets to a location goes on there through that location`() {
        // Given
        pollCourier(
            location = Location(2, 3),
            now = 0.0,
        )
        pollCourier(
            location = Location(4, 3),
            now = COURIER_MOVE_MS,
        )
        pollCourier(
            location = Location(4, 5),
            now = 1.5 * COURIER_MOVE_MS,
        )

        // When
        val courier = courierAt(2 * COURIER_MOVE_MS)

        // Then
        assertEquals(Position(4.0, 3.5), courier.position)
    }

    @Test
    fun `faster courier makes its last step to the order shorter than its speed at its speed`() {
        // Given
        pollCourier(
            location = Location(2, 3),
            now = 0.0,
        )
        pollCourier(
            location = Location(4, 3),
            now = COURIER_MOVE_MS,
        )
        pollCourier(
            location = Location(5, 3),
            now = 2 * COURIER_MOVE_MS,
        )

        // When
        val courier = courierAt(2.25 * COURIER_MOVE_MS)

        // Then
        assertEquals(Position(4.5, 3.0), courier.position)
    }

    @Test
    fun `courier that became busy where it stands is drawn busy`() {
        // Given
        pollCourier(
            location = Location(2, 3),
            now = 0.0,
        )
        pollCourier(
            location = Location(2, 3),
            now = COURIER_MOVE_MS,
            busy = true,
        )

        // When
        val courier = courierAt(COURIER_MOVE_MS)

        // Then
        assertTrue(courier.busy)
    }

    @Test
    fun `courier that delivered its order is drawn busy until it gets to the order`() {
        // Given
        pollCourier(
            location = Location(2, 3),
            now = 0.0,
            busy = true,
        )
        pollCourier(
            location = Location(3, 3),
            now = COURIER_MOVE_MS,
        )

        // When
        val courier = courierAt(1.5 * COURIER_MOVE_MS)

        // Then
        assertTrue(courier.busy)
    }

    @Test
    fun `courier that delivered its order is drawn free once it gets to the order`() {
        // Given
        pollCourier(
            location = Location(2, 3),
            now = 0.0,
            busy = true,
        )
        pollCourier(
            location = Location(3, 3),
            now = COURIER_MOVE_MS,
        )

        // When
        val courier = courierAt(2 * COURIER_MOVE_MS)

        // Then
        assertFalse(courier.busy)
    }

    @Test
    fun `courier that took an order next to it and delivered it between two polls is drawn busy on its way`() {
        // Given
        pollCourier(
            location = Location(2, 3),
            now = 0.0,
        )
        pollCourier(
            location = Location(2, 4),
            now = COURIER_MOVE_MS,
        )

        // When
        val courier = courierAt(1.5 * COURIER_MOVE_MS)

        // Then
        assertTrue(courier.busy)
    }

    @Test
    fun `courier the last poll misses is removed`() {
        // Given
        pollCourier(
            location = Location(2, 3),
            now = 0.0,
        )
        sut.updateCouriers(
            polled = emptyList(),
            now = COURIER_MOVE_MS,
        )

        // When
        val couriers = sut.frameAt(COURIER_MOVE_MS).couriers

        // Then
        assertEquals(emptyList(), couriers)
    }

    @Test
    fun `active order of a poll is drawn`() {
        // Given
        pollOrderActive(now = 0.0)

        // When
        val orders = sut.frameAt(0.5 * COURIER_MOVE_MS).orders

        // Then
        assertEquals(listOf(ORDER), orders)
    }

    @Test
    fun `completed order is drawn until its courier gets to it`() {
        // Given
        pollCourierOneStepBeforeOrder(now = 0.0)
        pollCourierDelivered(now = COURIER_MOVE_MS)
        pollOrderCompleted(now = COURIER_MOVE_MS)

        // When
        val orders = sut.frameAt(1.5 * COURIER_MOVE_MS).orders

        // Then
        assertEquals(listOf(ORDER), orders)
    }

    @Test
    fun `completed order is removed once its courier gets to it`() {
        // Given
        pollCourierOneStepBeforeOrder(now = 0.0)
        pollCourierDelivered(now = COURIER_MOVE_MS)
        pollOrderCompleted(now = COURIER_MOVE_MS)

        // When
        val orders = sut.frameAt(2 * COURIER_MOVE_MS).orders

        // Then
        assertEquals(emptyList(), orders)
    }

    @Test
    fun `completed order is drawn until its courier gets to it when the courier is polled there a poll later`() {
        // Given
        pollCourierOneStepBeforeOrder(now = 0.0)
        pollOrderCompleted(now = COURIER_MOVE_MS)
        pollCourierDelivered(now = 1.5 * COURIER_MOVE_MS)

        // When
        val orders = sut.frameAt(2 * COURIER_MOVE_MS).orders

        // Then
        assertEquals(listOf(ORDER), orders)
    }

    @Test
    fun `completed order is removed once its courier found further on gets to it on its way`() {
        // Given
        pollCourierOneStepBeforeOrder(now = 0.0)
        pollCourierDelivered(now = COURIER_MOVE_MS)
        pollOrderCompleted(now = COURIER_MOVE_MS)
        pollCourierWithNextOrder(now = 1.5 * COURIER_MOVE_MS)

        // When
        val orders = sut.frameAt(2.2 * COURIER_MOVE_MS).orders

        // Then
        assertEquals(emptyList(), orders)
    }

    @Test
    fun `delivered order is not drawn again once its courier goes on`() {
        // Given
        pollCourierOneStepBeforeOrder(now = 0.0)
        pollCourierDelivered(now = COURIER_MOVE_MS)
        pollOrderCompleted(now = COURIER_MOVE_MS)
        pollCourierWithNextOrder(now = 2.5 * COURIER_MOVE_MS)

        // When
        val orders = sut.frameAt(2.6 * COURIER_MOVE_MS).orders

        // Then
        assertEquals(emptyList(), orders)
    }

    @Test
    fun `completed order no courier gets to is removed three moves after it is completed`() {
        // Given
        pollOrderActive(now = 0.0)
        pollOrderCompleted(now = COURIER_MOVE_MS)

        // When
        val orders = sut.frameAt(COURIER_MOVE_MS + 3 * COURIER_MOVE_MS).orders

        // Then
        assertEquals(emptyList(), orders)
    }

    private fun pollCourier(
        location: Location,
        now: Double,
        busy: Boolean = false,
    ) {
        sut.updateCouriers(
            polled = listOf(
                Courier(
                    id = COURIER_ID,
                    location = location,
                    busy = busy,
                ),
            ),
            now = now,
        )
    }

    private fun courierAt(now: Double): DrawnCourier = sut
        .frameAt(now)
        .couriers
        .single()

    private fun pollOrderActive(now: Double) {
        sut.updateOrders(
            polled = listOf(ORDER),
            now = now,
        )
    }

    private fun pollCourierOneStepBeforeOrder(now: Double) {
        pollCourier(
            location = Location(2, 3),
            now = now,
            busy = true,
        )
        pollOrderActive(now)
    }

    private fun pollCourierDelivered(now: Double) {
        pollCourier(
            location = ORDER.location,
            now = now,
        )
    }

    private fun pollOrderCompleted(now: Double) {
        sut.updateOrders(
            polled = emptyList(),
            now = now,
        )
    }

    // The courier took the next order and stepped towards it
    private fun pollCourierWithNextOrder(now: Double) {
        pollCourier(
            location = Location(3, 4),
            now = now,
            busy = true,
        )
    }

    private companion object {
        const val COURIER_ID = "courier"

        val ORDER = Order(
            id = "order",
            location = Location(3, 3),
        )
    }
}
