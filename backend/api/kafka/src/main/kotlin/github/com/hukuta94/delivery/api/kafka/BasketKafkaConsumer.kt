package github.com.hukuta94.delivery.api.kafka

import com.google.protobuf.util.JsonFormat
import github.com.hukuta94.delivery.core.application.event.BasketConfirmedEvent
import github.com.hukuta94.delivery.core.application.usecase.event.SaveIntegrationEventUseCase
import org.apache.kafka.clients.consumer.ConsumerRecord
import org.slf4j.LoggerFactory
import org.springframework.kafka.annotation.KafkaListener
import java.util.*

class BasketKafkaConsumer(
    private val saveIntegrationEventUseCase: SaveIntegrationEventUseCase,
) {
    @KafkaListener(
        groupId = "basket-consumer-group",
        topics = [ "basket.confirmed" ],
    )
    fun basketConfirmedTopic(message: ConsumerRecord<String, String>) {
        LOG.info("Begin handling message with key: ${message.key()}")

        val basketConfirmedEventBuilder = BasketConfirmedIntegrationEvent.newBuilder()

        JSON_PARSER.merge(message.value(), basketConfirmedEventBuilder)

        val basketConfirmedEvent = basketConfirmedEventBuilder.build()

        val eventId = message.eventIdHeader() ?: basketConfirmedEvent.eventId.ifBlank {
            LOG.error("Message with key: ${message.key()} has no event id, rejected")
            return
        }

        val integrationEvent = BasketConfirmedEvent(
            eventId = UUID.fromString(eventId),
            basketId = UUID.fromString(basketConfirmedEvent.basketId),
            street = basketConfirmedEvent.address.street,
        )

        saveIntegrationEventUseCase(integrationEvent)

        LOG.info("Finish handling message with key: ${message.key()}")
    }

    private fun ConsumerRecord<String, String>.eventIdHeader(): String? =
        headers().lastHeader(EVENT_ID_HEADER)?.value()?.toString(Charsets.UTF_8)

    companion object {
        private const val EVENT_ID_HEADER = "eventId"

        private val JSON_PARSER = JsonFormat.parser()
        private val LOG = LoggerFactory.getLogger(BasketKafkaConsumer::class.java)
    }
}
