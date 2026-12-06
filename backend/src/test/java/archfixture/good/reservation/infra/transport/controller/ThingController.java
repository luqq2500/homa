package archfixture.good.reservation.infra.transport.controller;

import org.springframework.util.StringUtils;
import archfixture.good.reservation.usecase.dto.RunThingRequest;
import archfixture.good.reservation.usecase.port.in.ThingRunner;

public class ThingController {
    private final ThingRunner runner;

    public ThingController(ThingRunner runner) {
        this.runner = runner;
    }

    public void post(String id) {
        if (StringUtils.hasText(id)) {
            runner.run(new RunThingRequest(id));
        }
    }
}
