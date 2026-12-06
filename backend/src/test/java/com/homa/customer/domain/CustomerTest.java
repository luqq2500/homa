package com.homa.customer.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.customer.domain.Customer.Status;
import com.homa.customer.domain.exception.RuleViolation;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class CustomerTest {

    /** Aisyah registers with Google. */
    private static Customer aisyah() {
        return Customer.register("aisyah", "google|aisyah", "Aisyah", null, "012-345 6789", "12 Jalan Salak, Salak Tinggi", "Salak Tinggi",
                "Guardhouse: say unit B-12-3", "1.0");
    }

    private static Customer verifiedAisyah() {
        return aisyah().phoneVerified("012-345 6789");
    }

    private static void assertRefused(String rule, Runnable action) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(RuleViolation.class, e -> assertThat(e.rule()).isEqualTo(rule));
    }

    @Test
    @Tag("CUS-1")
    void registersWithNamePhoneAddressWithCityArrivalNoteAndAcceptedTerms() {
        Customer customer = aisyah();

        assertThat(customer.id()).isEqualTo("aisyah");
        assertThat(customer.subject()).isEqualTo("google|aisyah");
        assertThat(customer.name()).isEqualTo("Aisyah");
        assertThat(customer.address()).isEqualTo("12 Jalan Salak, Salak Tinggi");
        assertThat(customer.city()).isEqualTo("Salak Tinggi");
        assertThat(customer.arrivalNote()).isEqualTo("Guardhouse: say unit B-12-3");
        assertThat(customer.acceptedTermsVersion()).isEqualTo("1.0");
        assertThat(customer.pendingPhone()).isEqualTo("012-345 6789");
        assertThat(customer.verifiedPhone()).isNull();
        assertThat(customer.status()).isEqualTo(Status.ACTIVE);
        assertThat(customer.canReserve()).as("not until the phone is verified").isFalse();
    }

    @Test
    @Tag("CUS-1")
    void refusesRegistrationWithoutCity() {
        assertRefused("CUS-1", () -> Customer.register("a", "s", "Aisyah", null, "012", "12 Jalan Salak", null, "note", "1.0"));
        assertRefused("CUS-1", () -> Customer.register("a", "s", "Aisyah", null, "012", "12 Jalan Salak", " ", "note", "1.0"));
    }

    @Test
    @Tag("CUS-1")
    void refusesRegistrationWithoutAcceptingTermsOfService() {
        assertRefused("CUS-1", () -> Customer.register("a", "s", "Aisyah", null, "012", "12 Jalan Salak", "Salak Tinggi", "note", null));
        assertRefused("CUS-1", () -> Customer.register("a", "s", "Aisyah", null, "012", "12 Jalan Salak", "Salak Tinggi", "note", ""));
    }

    @Test
    @Tag("CUS-1")
    void refusesRegistrationWithoutNamePhoneAddressOrArrivalNote() {
        assertRefused("CUS-1", () -> Customer.register("a", "s", "", null, "012", "addr", "city", "note", "1.0"));
        assertRefused("CUS-1", () -> Customer.register("a", "s", "Aisyah", null, null, "addr", "city", "note", "1.0"));
        assertRefused("CUS-1", () -> Customer.register("a", "s", "Aisyah", null, "012", " ", "city", "note", "1.0"));
        assertRefused("CUS-1", () -> Customer.register("a", "s", "Aisyah", null, "012", "addr", "city", null, "1.0"));
    }

    @Test
    @Tag("CUS-1")
    void registersWithoutProfilePhoto() {
        assertThat(aisyah().photo()).isNull();
        assertThat(Customer.register("a", "s", "Aisyah", "photo-1", "012", "addr", "city", "note", "1.0").photo()).isEqualTo("photo-1");
    }

    @Test
    @Tag("CUS-3")
    void phoneIsVerifiedOnlyWithItsOneTimeCode() {
        // Aisyah enters the code sent by SMS to 012-345 6789: only then is the phone verified.
        Customer verified = aisyah().phoneVerified("012-345 6789");

        assertThat(verified.verifiedPhone()).isEqualTo("012-345 6789");
        assertThat(verified.pendingPhone()).isNull();
        assertThat(verified.canReserve()).isTrue();
        assertRefused("CUS-3", () -> aisyah().phoneVerified("019-999 9999"));
        assertRefused("CUS-3", () -> verifiedAisyah().phoneVerified("012-345 6789"));
    }

    @Test
    @Tag("CUS-3")
    void keepsOldPhoneUntilNewPhoneIsVerified() {
        // When she changes her number, the old one stays until the new one is verified.
        Customer changing = verifiedAisyah().changePhone("019-111 2222");

        assertThat(changing.verifiedPhone()).isEqualTo("012-345 6789");
        assertThat(changing.pendingPhone()).isEqualTo("019-111 2222");
        assertThat(changing.canReserve()).isTrue();
        Customer changed = changing.phoneVerified("019-111 2222");
        assertThat(changed.verifiedPhone()).isEqualTo("019-111 2222");
        assertThat(changed.pendingPhone()).isNull();
        assertRefused("CUS-1", () -> verifiedAisyah().changePhone(" "));
    }

    @Test
    @Tag("CUS-4")
    void holdsExactlyOneAddress() {
        // Aisyah moves to Cyberjaya: the new address replaces the old one.
        Customer moved = aisyah().changeAddress("5 Jalan Cyber, Cyberjaya", "Cyberjaya");

        assertThat(moved.address()).isEqualTo("5 Jalan Cyber, Cyberjaya");
        assertThat(moved.city()).isEqualTo("Cyberjaya");
        assertRefused("CUS-1", () -> aisyah().changeAddress("5 Jalan Cyber", null));
        assertRefused("CUS-1", () -> aisyah().changeAddress("", "Cyberjaya"));
    }

    @Test
    @Tag("CUS-5")
    void changesNamePhotoAddressAndArrivalNote() {
        Customer changed = verifiedAisyah()
                .changeName("Aisyah Binti Ali")
                .changePhoto("photo-2")
                .changeAddress("5 Jalan Cyber", "Cyberjaya")
                .changeArrivalNote("Gate 2")
                .changePhone("019-111 2222");

        assertThat(changed.name()).isEqualTo("Aisyah Binti Ali");
        assertThat(changed.photo()).isEqualTo("photo-2");
        assertThat(changed.address()).isEqualTo("5 Jalan Cyber");
        assertThat(changed.city()).isEqualTo("Cyberjaya");
        assertThat(changed.arrivalNote()).isEqualTo("Gate 2");
        assertThat(changed.pendingPhone()).isEqualTo("019-111 2222");
        assertThat(changed.verifiedPhone()).isEqualTo("012-345 6789");
        assertThat(changed.id()).isEqualTo("aisyah");
        assertThat(changed.subject()).isEqualTo("google|aisyah");
        assertThat(changed.acceptedTermsVersion()).isEqualTo("1.0");
        assertThat(changed.status()).isEqualTo(Status.ACTIVE);
        assertRefused("CUS-1", () -> aisyah().changeName(""));
        assertRefused("CUS-1", () -> aisyah().changeArrivalNote(null));
        assertThat(changed.changePhoto(null).photo()).as("a photo can be taken away").isNull();
    }

    @Test
    @Tag("CUS-7")
    void erasesPersonalDataOnlyAfterItsReservationsAreClosed() {
        // Aisyah's Saturday reservation is cancelled first; then her account is deleted.
        Customer requested = verifiedAisyah().requestDeletion();
        assertThat(requested.status()).isEqualTo(Status.DELETION_REQUESTED);
        assertThat(requested.canReserve()).isFalse();
        assertRefused("CUS-7", requested::erase);
        assertRefused("CUS-7", () -> verifiedAisyah().erase());

        Customer ready = requested.reservationsClosed();
        assertThat(ready.status()).isEqualTo(Status.READY_TO_ERASE);
        assertThat(ready.erase().status()).isEqualTo(Status.DELETED);
        assertRefused("CUS-7", () -> verifiedAisyah().reservationsClosed());
        assertRefused("CUS-7", requested::requestDeletion);
    }

    @Test
    @Tag("CUS-7")
    void deletedCustomerHoldsNoPersonalData() {
        Customer deleted = verifiedAisyah().changePhoto("photo-1").requestDeletion().reservationsClosed().erase();

        assertThat(deleted.id()).isEqualTo("aisyah");
        assertThat(deleted.status()).isEqualTo(Status.DELETED);
        assertThat(deleted.subject()).as("the sign-in is free to register again").isNull();
        assertThat(deleted.name()).isNull();
        assertThat(deleted.photo()).isNull();
        assertThat(deleted.verifiedPhone()).isNull();
        assertThat(deleted.pendingPhone()).isNull();
        assertThat(deleted.address()).isNull();
        assertThat(deleted.city()).isNull();
        assertThat(deleted.arrivalNote()).isNull();
        assertThat(deleted.acceptedTermsVersion()).isNull();
        assertThat(deleted.canReserve()).isFalse();
    }
}
