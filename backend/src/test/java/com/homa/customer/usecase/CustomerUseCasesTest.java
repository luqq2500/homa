package com.homa.customer.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.customer.domain.Customer;
import com.homa.customer.domain.exception.RuleViolation;
import com.homa.customer.usecase.dto.AccountDeletionRequest;
import com.homa.customer.usecase.dto.CustomerRegistrationRequest;
import com.homa.customer.usecase.dto.CustomerSignInRequest;
import com.homa.customer.usecase.dto.MyAccountChangeRequest;
import com.homa.customer.usecase.dto.MyDataRequest;
import com.homa.customer.usecase.dto.PhoneVerificationRequest;
import com.homa.customer.usecase.exception.CustomerAlreadyRegistered;
import com.homa.customer.usecase.exception.CustomerNotFound;
import com.homa.customer.usecase.ie.HandleCustomerReservationsClosedIE;
import com.homa.customer.usecase.port.out.CustomerIEPublisher;
import com.homa.customer.usecase.port.out.CustomerMediaStore;
import com.homa.customer.usecase.port.out.CustomerRepository;
import com.homa.customer.usecase.port.out.OneTimeCodes;
import com.homa.ie.events.CustomerDataRequestedIE;
import com.homa.ie.events.CustomerDeletedIE;
import com.homa.ie.events.CustomerDeletionRequestedIE;
import com.homa.ie.events.CustomerProfileChangedIE;
import com.homa.ie.events.CustomerReservationsClosedIE;
import com.homa.ie.port.IntegrationEvent;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class CustomerUseCasesTest {

    private static final Instant NOW = Instant.parse("2026-12-07T04:00:00Z");
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private final Map<String, Customer> stored = new LinkedHashMap<>();
    private final List<String> codesSent = new ArrayList<>();
    private final Map<String, String> rightCodes = new LinkedHashMap<>();
    private final List<String> deletedPhotos = new ArrayList<>();
    private final List<IntegrationEvent> events = new ArrayList<>();

    private final CustomerRepository customers = new CustomerRepository() {
        @Override
        public void save(Customer customer) {
            stored.put(customer.id(), customer);
        }

        @Override
        public Optional<Customer> findById(String customerId) {
            return Optional.ofNullable(stored.get(customerId));
        }

        @Override
        public Optional<Customer> findBySubject(String subject) {
            return stored.values().stream().filter(c -> subject.equals(c.subject())).findFirst();
        }
    };
    private final OneTimeCodes codes = new OneTimeCodes() {
        @Override
        public void send(String phone) {
            codesSent.add(phone);
            rightCodes.put(phone, "123456");
        }

        @Override
        public boolean matches(String phone, String code) {
            return code.equals("123456");
        }
    };
    private final CustomerMediaStore media = deletedPhotos::add;
    private final CustomerIEPublisher publisher = events::add;
    private final ProfileChanges profileChanges = new ProfileChanges(publisher, clock);

    private CustomerRegistrationRequest aisyahRegisters() {
        return new CustomerRegistrationRequest("google|aisyah", "Aisyah", null, "012-345 6789", "12 Jalan Salak, Salak Tinggi", "Salak Tinggi",
                "Guardhouse: say unit B-12-3", "1.0");
    }

    private String registered() {
        String id = new RegisterCustomer(customers, codes, profileChanges).register(aisyahRegisters()).customerId();
        events.clear();
        return id;
    }

    private String registeredAndVerified() {
        String id = new RegisterCustomer(customers, codes, profileChanges).register(aisyahRegisters()).customerId();
        new VerifyPhone(customers, codes, profileChanges).verify(new PhoneVerificationRequest(id, "123456"));
        events.clear();
        codesSent.clear();
        return id;
    }

    @Test
    @Tag("CUS-2")
    void signsInExistingCustomerByGoogleOrAppleSubject() {
        // Aisyah signs in with Google in one tap.
        String id = registered();

        var response = new SignInCustomer(customers).signIn(new CustomerSignInRequest("google|aisyah"));

        assertThat(response.registered()).isTrue();
        assertThat(response.customerId()).isEqualTo(id);
    }

    @Test
    @Tag("CUS-2")
    void unknownSubjectIsAskedToRegister() {
        var response = new SignInCustomer(customers).signIn(new CustomerSignInRequest("apple|stranger"));

        assertThat(response.registered()).isFalse();
        assertThat(response.customerId()).isNull();
    }

    @Test
    @Tag("CUS-1")
    @Tag("CUS-3")
    void registersAndSendsOneTimeCodeBySms() {
        String id = new RegisterCustomer(customers, codes, profileChanges).register(aisyahRegisters()).customerId();

        Customer customer = stored.get(id);
        assertThat(customer.name()).isEqualTo("Aisyah");
        assertThat(customer.city()).isEqualTo("Salak Tinggi");
        assertThat(customer.pendingPhone()).isEqualTo("012-345 6789");
        assertThat(customer.verifiedPhone()).isNull();
        assertThat(codesSent).containsExactly("012-345 6789");
        CustomerProfileChangedIE event = (CustomerProfileChangedIE) events.get(0);
        assertThat(events).hasSize(1);
        assertThat(event.customerId()).isEqualTo(id);
        assertThat(event.phoneVerified()).isFalse();
        assertThat(event.phone()).isNull();
        assertThat(event.address()).isEqualTo("12 Jalan Salak, Salak Tinggi");
        assertThat(event.city()).isEqualTo("Salak Tinggi");
        assertThat(event.arrivalNote()).isEqualTo("Guardhouse: say unit B-12-3");
        assertThat(event.name()).isEqualTo("Aisyah");
        assertThat(event.occurredAt()).isEqualTo(NOW);
    }

    @Test
    @Tag("CUS-1")
    void aRegistrationThatBreaksARuleSavesNothingAndSendsNoCode() {
        CustomerRegistrationRequest withoutTerms = new CustomerRegistrationRequest("google|aisyah", "Aisyah", null, "012", "addr", "city", "note", null);

        assertThatThrownBy(() -> new RegisterCustomer(customers, codes, profileChanges).register(withoutTerms)).isInstanceOf(RuleViolation.class);

        assertThat(stored).isEmpty();
        assertThat(codesSent).isEmpty();
        assertThat(events).isEmpty();
    }

    @Test
    @Tag("CUS-2")
    void refusesSecondCustomerAccountForSameSubject() {
        registered();

        assertThatThrownBy(() -> new RegisterCustomer(customers, codes, profileChanges).register(aisyahRegisters()))
                .isInstanceOf(CustomerAlreadyRegistered.class);

        assertThat(stored).hasSize(1);
        assertThat(codesSent).hasSize(1);
    }

    @Test
    @Tag("CUS-3")
    void verifiedPhonePublishesProfileChanged() {
        String id = registered();

        var response = new VerifyPhone(customers, codes, profileChanges).verify(new PhoneVerificationRequest(id, "123456"));

        assertThat(response.verified()).isTrue();
        assertThat(stored.get(id).verifiedPhone()).isEqualTo("012-345 6789");
        assertThat(stored.get(id).canReserve()).isTrue();
        CustomerProfileChangedIE event = (CustomerProfileChangedIE) events.get(0);
        assertThat(events).hasSize(1);
        assertThat(event.phoneVerified()).isTrue();
        assertThat(event.phone()).isEqualTo("012-345 6789");
    }

    @Test
    @Tag("CUS-3")
    void aWrongCodeVerifiesNothing() {
        String id = registered();

        var response = new VerifyPhone(customers, codes, profileChanges).verify(new PhoneVerificationRequest(id, "000000"));

        assertThat(response.verified()).isFalse();
        assertThat(stored.get(id).verifiedPhone()).isNull();
        assertThat(events).isEmpty();
        assertThat(new VerifyPhone(customers, codes, profileChanges).verify(new PhoneVerificationRequest(registeredAndVerifiedOther(), "123456")).verified())
                .as("nothing pending to verify")
                .isFalse();
        assertThatThrownBy(() -> new VerifyPhone(customers, codes, profileChanges).verify(new PhoneVerificationRequest("nobody", "123456")))
                .isInstanceOf(CustomerNotFound.class);
    }

    private String registeredAndVerifiedOther() {
        String id = new RegisterCustomer(customers, codes, profileChanges)
                .register(new CustomerRegistrationRequest("google|mei", "Mei", null, "013-000 1111", "addr", "Cyberjaya", "note", "1.0"))
                .customerId();
        new VerifyPhone(customers, codes, profileChanges).verify(new PhoneVerificationRequest(id, "123456"));
        return id;
    }

    @Test
    @Tag("CUS-5")
    void changedAddressPublishesProfileChanged() {
        // Aisyah moves to Cyberjaya on Thursday and changes her address.
        String id = registeredAndVerified();

        var response = new ChangeMyAccount(customers, codes, profileChanges)
                .change(new MyAccountChangeRequest(id, null, null, null, "5 Jalan Cyber", "Cyberjaya", null));

        assertThat(response.phoneCodeSent()).isFalse();
        assertThat(stored.get(id).city()).isEqualTo("Cyberjaya");
        assertThat(stored.get(id).name()).isEqualTo("Aisyah");
        assertThat(stored.get(id).arrivalNote()).isEqualTo("Guardhouse: say unit B-12-3");
        CustomerProfileChangedIE event = (CustomerProfileChangedIE) events.get(0);
        assertThat(events).hasSize(1);
        assertThat(event.city()).isEqualTo("Cyberjaya");
        assertThat(event.address()).isEqualTo("5 Jalan Cyber");
        assertThat(codesSent).isEmpty();
    }

    @Test
    @Tag("CUS-3")
    @Tag("CUS-5")
    void changedPhoneSendsNewOneTimeCode() {
        String id = registeredAndVerified();

        var response = new ChangeMyAccount(customers, codes, profileChanges)
                .change(new MyAccountChangeRequest(id, "Aisyah Ali", "photo-2", "019-111 2222", null, null, "Gate 2"));

        assertThat(response.phoneCodeSent()).isTrue();
        assertThat(codesSent).containsExactly("019-111 2222");
        Customer customer = stored.get(id);
        assertThat(customer.verifiedPhone()).as("the old number stays until the new one is verified").isEqualTo("012-345 6789");
        assertThat(customer.pendingPhone()).isEqualTo("019-111 2222");
        assertThat(customer.name()).isEqualTo("Aisyah Ali");
        assertThat(customer.photo()).isEqualTo("photo-2");
        assertThat(customer.arrivalNote()).isEqualTo("Gate 2");
        assertThat(((CustomerProfileChangedIE) events.get(0)).phone()).isEqualTo("012-345 6789");
    }

    @Test
    @Tag("CUS-5")
    void eachDetailChangesOnItsOwnAndTheRestStayAsTheyAre() {
        String id = registeredAndVerified();
        ChangeMyAccount changer = new ChangeMyAccount(customers, codes, profileChanges);

        changer.change(new MyAccountChangeRequest(id, "Aisyah Ali", null, null, null, null, null));
        assertThat(stored.get(id).name()).isEqualTo("Aisyah Ali");
        assertThat(stored.get(id).photo()).isNull();
        assertThat(stored.get(id).arrivalNote()).isEqualTo("Guardhouse: say unit B-12-3");
        assertThat(stored.get(id).city()).isEqualTo("Salak Tinggi");

        changer.change(new MyAccountChangeRequest(id, null, "photo-9", null, null, null, null));
        assertThat(stored.get(id).photo()).isEqualTo("photo-9");
        assertThat(stored.get(id).name()).isEqualTo("Aisyah Ali");

        changer.change(new MyAccountChangeRequest(id, null, null, null, null, null, "Gate 2"));
        assertThat(stored.get(id).arrivalNote()).isEqualTo("Gate 2");
        assertThat(stored.get(id).photo()).isEqualTo("photo-9");
        assertThat(stored.get(id).address()).isEqualTo("12 Jalan Salak, Salak Tinggi");
        assertThat(events).hasSize(3);
    }

    @Test
    @Tag("CUS-4")
    void anAddressAndItsCityAreChangedTogether() {
        String id = registeredAndVerified();
        ChangeMyAccount changer = new ChangeMyAccount(customers, codes, profileChanges);

        assertThatThrownBy(() -> changer.change(new MyAccountChangeRequest(id, null, null, null, "5 Jalan Cyber", null, null))).isInstanceOf(RuleViolation.class);
        assertThatThrownBy(() -> changer.change(new MyAccountChangeRequest(id, null, null, null, null, "Cyberjaya", null))).isInstanceOf(RuleViolation.class);

        assertThat(stored.get(id).city()).isEqualTo("Salak Tinggi");
        assertThat(events).isEmpty();
    }

    @Test
    @Tag("CUS-3")
    void keepingTheSamePhoneSendsNoCode() {
        String id = registeredAndVerified();

        var response = new ChangeMyAccount(customers, codes, profileChanges)
                .change(new MyAccountChangeRequest(id, null, null, "012-345 6789", null, null, null));

        assertThat(response.phoneCodeSent()).isFalse();
        assertThat(codesSent).isEmpty();
        assertThat(stored.get(id).pendingPhone()).isNull();
        assertThatThrownBy(() -> new ChangeMyAccount(customers, codes, profileChanges)
                        .change(new MyAccountChangeRequest("nobody", "x", null, null, null, null, null)))
                .isInstanceOf(CustomerNotFound.class);
    }

    @Test
    @Tag("CUS-6")
    void dataRequestPublishesCustomerDataRequested() {
        // Aisyah taps Request my data on Monday: a case opens.
        String id = registeredAndVerified();

        var response = new RequestMyData(customers, publisher, clock).request(new MyDataRequest(id));

        assertThat(response.requested()).isTrue();
        CustomerDataRequestedIE event = (CustomerDataRequestedIE) events.get(0);
        assertThat(events).hasSize(1);
        assertThat(event.customerId()).isEqualTo(id);
        assertThat(event.occurredAt()).isEqualTo(NOW);
        assertThatThrownBy(() -> new RequestMyData(customers, publisher, clock).request(new MyDataRequest("nobody"))).isInstanceOf(CustomerNotFound.class);
    }

    @Test
    @Tag("CUS-7")
    void deletionMarksCustomerPendingAndPublishesDeletionRequested() {
        String id = registeredAndVerified();

        var response = new DeleteMyAccount(customers, publisher, clock).delete(new AccountDeletionRequest(id));

        assertThat(response.status()).isEqualTo("DELETION_REQUESTED");
        assertThat(stored.get(id).status()).isEqualTo(Customer.Status.DELETION_REQUESTED);
        assertThat(stored.get(id).name()).as("nothing is erased until the reservations are closed").isEqualTo("Aisyah");
        CustomerDeletionRequestedIE event = (CustomerDeletionRequestedIE) events.get(0);
        assertThat(events).hasSize(1);
        assertThat(event.customerId()).isEqualTo(id);
        assertThatThrownBy(() -> new DeleteMyAccount(customers, publisher, clock).delete(new AccountDeletionRequest(id))).isInstanceOf(RuleViolation.class);
        assertThatThrownBy(() -> new DeleteMyAccount(customers, publisher, clock).delete(new AccountDeletionRequest("nobody"))).isInstanceOf(CustomerNotFound.class);
    }

    @Test
    @Tag("CUS-7")
    void erasesAccountKeepsNoPaymentDetailsAndPublishesCustomerDeleted() {
        String id = registeredAndVerified();
        stored.put(id, stored.get(id).changePhoto("photo-1"));
        new DeleteMyAccount(customers, publisher, clock).delete(new AccountDeletionRequest(id));
        events.clear();

        new HandleCustomerReservationsClosedIE(customers, media, publisher, clock)
                .handle(new CustomerReservationsClosedIE(UUID.randomUUID(), NOW, id));

        Customer erased = stored.get(id);
        assertThat(erased.status()).isEqualTo(Customer.Status.DELETED);
        assertThat(erased.name()).isNull();
        assertThat(erased.verifiedPhone()).isNull();
        assertThat(deletedPhotos).containsExactly("photo-1");
        CustomerDeletedIE deleted = (CustomerDeletedIE) events.get(0);
        assertThat(events).hasSize(1);
        assertThat(deleted.customerId()).isEqualTo(id);
        assertThat(customers.findBySubject("google|aisyah")).as("the sign-in can register again").isEmpty();
    }

    @Test
    @Tag("CUS-7")
    void anAccountWithoutAPhotoDeletesNoPhotoAndAnUnknownCustomerIsIgnored() {
        String id = registeredAndVerified();
        new DeleteMyAccount(customers, publisher, clock).delete(new AccountDeletionRequest(id));
        HandleCustomerReservationsClosedIE handler = new HandleCustomerReservationsClosedIE(customers, media, publisher, clock);

        handler.handle(new CustomerReservationsClosedIE(UUID.randomUUID(), NOW, id));
        handler.handle(new CustomerReservationsClosedIE(UUID.randomUUID(), NOW, "nobody"));

        assertThat(deletedPhotos).isEmpty();
        assertThat(events.stream().filter(CustomerDeletedIE.class::isInstance)).hasSize(1);
    }

    @Test
    @Tag("CUS-7")
    void anAccountThatDidNotAskToBeDeletedIsNotErased() {
        String id = registeredAndVerified();

        assertThatThrownBy(() -> new HandleCustomerReservationsClosedIE(customers, media, publisher, clock)
                        .handle(new CustomerReservationsClosedIE(UUID.randomUUID(), NOW, id)))
                .isInstanceOf(RuleViolation.class);

        assertThat(stored.get(id).name()).isEqualTo("Aisyah");
    }
}
