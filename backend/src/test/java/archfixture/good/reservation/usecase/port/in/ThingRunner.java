package archfixture.good.reservation.usecase.port.in;

import archfixture.good.reservation.usecase.dto.RunThingRequest;

public interface ThingRunner {
    void run(RunThingRequest request);
}
