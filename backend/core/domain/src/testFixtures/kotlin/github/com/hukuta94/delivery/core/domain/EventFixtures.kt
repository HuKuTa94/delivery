@file:Suppress(
    "MatchingDeclarationName",
    "Filename",
    "Reason: In real application may be more events"
)

package github.com.hukuta94.delivery.core.domain

import java.util.UUID

class FakeDomainEvent(
    override val eventId: UUID = UUID.randomUUID(),
) : DomainEvent()

class AnotherFakeDomainEvent(
    override val eventId: UUID = UUID.randomUUID(),
) : DomainEvent()
