package archfixture.good.reservation.infra.event;

import archfixture.good.ie.events.ThingHappenedIE;
import archfixture.good.shared.Clockwork;

public class ThingEvents {
    Object publish(ThingHappenedIE event) {
        return new Clockwork().now();
    }
}
