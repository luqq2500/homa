package archfixture.good.ie.events;

import archfixture.good.ie.port.IntegrationEvent;
import archfixture.good.kernel.Amount;

public record ThingHappenedIE(String id, Amount amount, java.util.List<Line> lines) implements IntegrationEvent {
    public record Line(String name) {}
}
