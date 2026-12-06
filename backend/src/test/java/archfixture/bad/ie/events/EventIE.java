package archfixture.bad.ie.events;

import archfixture.bad.ie.port.IntegrationEvent;

public record EventIE(String id) implements IntegrationEvent {}
