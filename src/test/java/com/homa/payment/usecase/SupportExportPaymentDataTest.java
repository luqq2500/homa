package com.homa.payment.usecase;

import static com.homa.testsupport.Exported.list;
import static org.assertj.core.api.Assertions.assertThat;

import com.homa.payment.usecase.dto.ExportPersonalDataRequest;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** What Payment tells Support when a customer asks for their personal data. */
class SupportExportPaymentDataTest {

    private final PaymentWorld world = new PaymentWorld();
    private final SupportExportPaymentData export = new SupportExportPaymentData(world.payments);

    @Test
    void thePaymentsOfACustomerAreListedWithWhatBecameOfThem() {
        world.theCustomerPays();

        Map<String, Object> data =
                export.export(new ExportPersonalDataRequest(PaymentWorld.AISYAH)).data();

        assertThat(data).containsOnlyKeys("payments");
        assertThat(list(data.get("payments"))).singleElement().satisfies(payment -> {
            assertThat(payment)
                    .containsEntry("checkoutId", PaymentWorld.CHECKOUT)
                    .containsEntry("amountSen", PaymentWorld.TOTAL.sen())
                    .containsEntry("status", "HELD")
                    .containsEntry("confirmedAt", world.clock.instant().toString());
        });
    }

    @Test
    void aPaymentNotYetConfirmedHasNoConfirmationTime() {
        world.theCustomerStartsHerCheckout();

        Map<String, Object> data =
                export.export(new ExportPersonalDataRequest(PaymentWorld.AISYAH)).data();

        assertThat(list(data.get("payments"))).singleElement().satisfies(payment -> {
            assertThat(payment)
                    .containsEntry("status", "AWAITING_PAYMENT")
                    .containsEntry("confirmedAt", null);
        });
    }

    @Test
    void anotherCustomersPaymentsAreNotIncluded() {
        world.theCustomerPays();

        Map<String, Object> data =
                export.export(new ExportPersonalDataRequest("GOOGLE:google-stranger")).data();

        assertThat(list(data.get("payments"))).isEmpty();
    }
}
