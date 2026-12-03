package github.com.hukuta94.delivery.api.kafka

import com.google.protobuf.util.JsonFormat
import github.com.hukuta94.delivery.core.application.port.repository.event.InboxEventRepositoryFake
import github.com.hukuta94.delivery.core.application.usecase.event.SaveIntegrationEventUseCase
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import org.apache.kafka.clients.consumer.ConsumerRecord
import java.util.UUID

internal class BasketKafkaConsumerTest : StringSpec({

    lateinit var inbox: InboxEventRepositoryFake
    lateinit var sut: BasketKafkaConsumer

    beforeTest {
        inbox = InboxEventRepositoryFake()
        sut = BasketKafkaConsumer(SaveIntegrationEventUseCase(inbox))
    }

    "A basket confirmation delivered twice is stored in the inbox once" {
        // Given
        val eventId = UUID.randomUUID()
        val message = basketConfirmedMessage(
            fieldEventId = eventId,
            headerEventId = eventId,
        )

        // When
        repeat(2) { sut.basketConfirmedTopic(message) }

        // Then
        inbox.savedEvents.map { it.eventId } shouldBe listOf(eventId)
    }

    "A basket confirmation without the event id header keeps the event id of its contract" {
        // Given
        val eventId = UUID.randomUUID()
        val message = basketConfirmedMessage(
            fieldEventId = eventId,
            headerEventId = null,
        )

        // When
        sut.basketConfirmedTopic(message)

        // Then
        inbox.savedEvents.map { it.eventId } shouldBe listOf(eventId)
    }

    "A basket confirmation without an event id is not stored in the inbox" {
        // Given
        val message = basketConfirmedMessage(
            fieldEventId = null,
            headerEventId = null,
        )

        // When
        sut.basketConfirmedTopic(message)

        // Then
        inbox.savedEvents.shouldBeEmpty()
    }
})

private const val TOPIC = "basket.confirmed"
private const val EVENT_ID_HEADER = "eventId"

private fun basketConfirmedMessage(
    fieldEventId: UUID?,
    headerEventId: UUID?,
): ConsumerRecord<String, String> {
    val basketId = UUID.randomUUID().toString()
    val event = basketConfirmedIntegrationEvent {
        this.basketId = basketId
        address = address {
            street = "Consumer test street"
        }
        fieldEventId?.let { eventId = it.toString() }
    }
    return ConsumerRecord(
        TOPIC,
        0,
        0L,
        basketId,
        JsonFormat.printer().print(event),
    ).apply {
        headerEventId?.let { headers().add(EVENT_ID_HEADER, it.toString().toByteArray()) }
    }
}
