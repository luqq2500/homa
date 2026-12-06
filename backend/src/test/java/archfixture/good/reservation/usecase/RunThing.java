package archfixture.good.reservation.usecase;

import archfixture.good.ie.events.ThingHappenedIE;
import archfixture.good.kernel.Amount;
import archfixture.good.reservation.domain.Thing;
import archfixture.good.reservation.usecase.dto.RunThingRequest;
import archfixture.good.reservation.usecase.port.in.ThingRunner;

public class RunThing implements ThingRunner {
    @Override
    public void run(RunThingRequest request) {
        new ThingHappenedIE(request.id(), new Thing(new Amount(1)).amount(), java.util.List.of());
    }
}
