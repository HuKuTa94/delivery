package github.com.hukuta94.delivery.core.application.port.repository.event

import github.com.hukuta94.delivery.core.domain.DomainEvent
import java.util.UUID

/** Keeps the first event of each event id, as the port requires. */
class InboxEventRepositoryFake : InboxEventRepositoryPort {

    val savedEvents: List<DomainEvent>
        get() = eventsById.values.toList()

    private val eventsById = linkedMapOf<UUID, DomainEvent>()

    override fun saveIntegrationEvent(integrationEvent: DomainEvent): Boolean =
        eventsById.putIfAbsent(integrationEvent.eventId, integrationEvent) == null
}
