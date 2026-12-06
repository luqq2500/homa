package archfixture.bad.ie.events;

import archfixture.bad.ie.port.IntegrationEvent;
import archfixture.bad.reservation.domain.Thing;

public record CarriesDomainIE(Thing thing) implements IntegrationEvent {}
