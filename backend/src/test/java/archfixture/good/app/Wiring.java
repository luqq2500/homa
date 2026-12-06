package archfixture.good.app;

import archfixture.good.reservation.infra.transport.controller.ThingController;
import archfixture.good.reservation.usecase.RunThing;

public class Wiring {
    Object wire() {
        return new ThingController(new RunThing());
    }
}
