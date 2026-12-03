package github.com.hukuta94.delivery.infrastructure.kafka

import github.com.hukuta94.delivery.core.domain.aggregate.order.orderAssignedEvent
import github.com.hukuta94.delivery.core.domain.aggregate.order.orderCompletedEvent
import github.com.hukuta94.delivery.infrastructure.kafka.integration.KafkaTestContainer
import io.kotest.assertions.assertSoftly
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import org.apache.kafka.clients.consumer.ConsumerRecord
import org.apache.kafka.clients.producer.ProducerConfig
import org.apache.kafka.common.serialization.ByteArrayDeserializer
import org.apache.kafka.common.serialization.ByteArraySerializer
import org.apache.kafka.common.serialization.UUIDDeserializer
import org.apache.kafka.common.serialization.UUIDSerializer
import org.springframework.kafka.core.DefaultKafkaConsumerFactory
import org.springframework.kafka.core.DefaultKafkaProducerFactory
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.kafka.test.utils.KafkaTestUtils
import java.time.Duration
import java.util.UUID

internal class OrderKafkaProducerIT : StringSpec({

    val topic = "order.status.changed"
    val producerProperties = mapOf<String, Any>(
        ProducerConfig.ACKS_CONFIG to "all",
        ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG to true,
        ProducerConfig.BOOTSTRAP_SERVERS_CONFIG to KafkaTestContainer.bootstrapServers,
        ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG to UUIDSerializer::class.java,
        ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG to ByteArraySerializer::class.java,
    )
    val kafkaTemplate = KafkaTemplate(DefaultKafkaProducerFactory<UUID, ByteArray>(producerProperties))
    val sut = OrderKafkaProducer(kafkaTemplate)

    fun assertPublished(
        orderId: UUID,
        expectedStatus: OrderStatus,
        expectedEventId: UUID,
    ) {
        val record = consumeRecordsWithKey(
            topic = topic,
            key = orderId,
            count = 1,
        ).single()
        assertSoftly {
            record.key() shouldBe orderId
            record.eventIdHeader() shouldBe expectedEventId.toString()
            val payload = OrderStatusChangedIntegrationEvent.parseFrom(record.value())
            payload.orderId shouldBe orderId.toString()
            payload.orderStatus shouldBe expectedStatus
            payload.eventId shouldBe expectedEventId.toString()
        }
    }

    "publishes OrderAssigned to the broker with the orderId as key, Assigned status and the event id" {
        val event = orderAssignedEvent()

        sut.publishOrderAssignedDomainEvent(event)

        assertPublished(
            orderId = event.orderId,
            expectedStatus = OrderStatus.Assigned,
            expectedEventId = event.eventId,
        )
    }

    "publishes OrderCompleted to the broker with the orderId as key, Completed status and the event id" {
        val event = orderCompletedEvent()

        sut.publishOrderCompletedDomainEvent(event)

        assertPublished(
            orderId = event.orderId,
            expectedStatus = OrderStatus.Completed,
            expectedEventId = event.eventId,
        )
    }

    "publishes one event sent twice as two messages with its event id" {
        // Given
        val event = orderCompletedEvent()

        // When
        repeat(2) { sut.publishOrderCompletedDomainEvent(event) }

        // Then
        val records = consumeRecordsWithKey(
            topic = topic,
            key = event.orderId,
            count = 2,
        )
        assertSoftly {
            records.map { it.eventIdHeader() } shouldBe List(2) { event.eventId.toString() }
            records.map { OrderStatusChangedIntegrationEvent.parseFrom(it.value()).eventId } shouldBe
                List(2) { event.eventId.toString() }
        }
    }
})

private const val EVENT_ID_HEADER = "eventId"
private const val POLL_ATTEMPTS = 30
private val POLL_INTERVAL = Duration.ofMillis(500)

/**
 * Polls a fresh consumer (own group, read from earliest) until [count] records with [key] appear on [topic],
 * since broker delivery is asynchronous and the topic is shared between tests.
 */
private fun consumeRecordsWithKey(
    topic: String,
    key: UUID,
    count: Int,
): List<ConsumerRecord<UUID, ByteArray>> {
    val consumerProperties = KafkaTestUtils.consumerProps(
        KafkaTestContainer.bootstrapServers,
        "it-${UUID.randomUUID()}",
        "false",
    )
    val consumerFactory = DefaultKafkaConsumerFactory(consumerProperties, UUIDDeserializer(), ByteArrayDeserializer())
    val records = consumerFactory.createConsumer().use { consumer ->
        consumer.subscribe(listOf(topic))
        generateSequence { consumer.poll(POLL_INTERVAL) }
            .take(POLL_ATTEMPTS)
            .flatMap { it.records(topic).asSequence() }
            .filter { it.key() == key }
            .take(count)
            .toList()
    }
    check(records.size == count) {
        "${records.size} of $count records with key=$key received from topic '$topic' within the timeout"
    }
    return records
}

private fun ConsumerRecord<UUID, ByteArray>.eventIdHeader(): String? =
    headers().lastHeader(EVENT_ID_HEADER)?.value()?.toString(Charsets.UTF_8)
