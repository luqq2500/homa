package com.homa.reservation.usecase;

import static com.homa.testsupport.Exported.list;
import static com.homa.testsupport.Exported.map;
import static org.assertj.core.api.Assertions.assertThat;

import com.homa.reservation.domain.Scenes;
import com.homa.reservation.usecase.dto.CompleteJobRequest;
import com.homa.reservation.usecase.dto.ExportPersonalDataRequest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** What Reservation tells Support staff when a customer asks for their personal data: their address and each reservation. */
class SupportExportReservationDataTest {

    private final ReservationWorld world = new ReservationWorld();
    private final SupportExportReservationData export =
            new SupportExportReservationData(world.customerProfiles, world.reservations);

    private String aisyahId() {
        return Scenes.aisyah().id().value();
    }

    @Test
    void theAddressOnTheCustomersProfileIsExported() {
        Map<String, Object> data = export.export(new ExportPersonalDataRequest(aisyahId())).data();

        assertThat(map(data.get("profile")))
                .containsEntry("address", "12 Jalan Salak 3")
                .containsEntry("city", "Salak Tinggi")
                .containsEntry("arrivalNote", "Guardhouse: say unit B-12-3");
        assertThat(list(data.get("reservations"))).isEmpty();
    }

    @Test
    void eachReservationOfTheCustomerIsExportedWithWhatItHoldsAboutThem() {
        String id = world.aisyahsJobIsReservedAndTheClockMovesToSaturday(14, 5);
        world.completeJob.complete(new CompleteJobRequest(ReservationWorld.AZMAN, id, List.of("photos/kitchen-after")));

        Map<String, Object> data = export.export(new ExportPersonalDataRequest(aisyahId())).data();

        assertThat(list(data.get("reservations"))).hasSize(1);
        assertThat(list(data.get("reservations")).get(0))
                .containsEntry("reservationId", id)
                .containsEntry("providerId", ReservationWorld.KEMAS_HOME.value())
                .containsEntry("status", "COMPLETED")
                .containsEntry("jobStart", Scenes.saturdayAt(10, 0).toString())
                .containsEntry("jobEnd", Scenes.saturdayAt(14, 0).toString())
                .containsEntry("address", "12 Jalan Salak 3")
                .containsEntry("city", "Salak Tinggi")
                .containsEntry("arrivalNote", "Guardhouse: say unit B-12-3")
                .containsEntry("afterPhotos", List.of("photos/kitchen-after"))
                .containsEntry("totalSen", Scenes.aisyahsCheckout().total().sen());
    }

    @Test
    void aCustomerWithoutAProfileHasNoProfileSection() {
        Map<String, Object> data = export.export(new ExportPersonalDataRequest("nobody-1")).data();

        assertThat(data).containsOnlyKeys("reservations");
        assertThat(list(data.get("reservations"))).isEmpty();
    }

    @Test
    void anotherCustomersReservationsAreNotIncluded() {
        world.aisyahsJobIsReserved();

        Map<String, Object> data =
                export.export(new ExportPersonalDataRequest(Scenes.mei().id().value())).data();

        assertThat(list(data.get("reservations"))).isEmpty();
    }
}
