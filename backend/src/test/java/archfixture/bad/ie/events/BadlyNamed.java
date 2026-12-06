package archfixture.bad.ie.events;

import archfixture.bad.ie.port.IntegrationEvent;

public record BadlyNamed(String id) implements IntegrationEvent {}
