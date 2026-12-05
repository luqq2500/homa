package com.homa.provider.infra.persistent;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.kernel.Money;
import com.homa.provider.domain.AcceptancePolicy;
import com.homa.provider.domain.CheckBuilder;
import com.homa.provider.domain.Offering;
import com.homa.provider.domain.Person;
import com.homa.provider.domain.Presets;
import com.homa.provider.domain.Provider;
import com.homa.provider.domain.ProviderId;
import com.homa.provider.domain.WorkingDay;
import com.homa.provider.domain.WorkingHours;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class JdbcOfferingsTest {

    private final ProviderDatabase db = new ProviderDatabase();
    private final Presets presets = db.presetCatalog().presets();

    private Offering kemasHomeOffering(Provider provider) {
        Offering offering = Offering.start(provider.id(), Money.ofRinggit(25));
        offering.choose(
                Set.of("kitchen cleaning", "laundry folding", "bathroom cleaning"),
                Set.of("vacuum cleaner"),
                Set.of("Salak Tinggi", "Cyberjaya", "Putrajaya"),
                presets);
        offering.setTravelFee(Money.ofRinggit(20));
        return offering;
    }

    @Test
    @Tag("OFFER-1")
    void aSavedOfferingComesBackWithItsJobsToolsAndCities() {
        Provider kemasHome = db.savedKemasHome();
        db.offerings.save(kemasHomeOffering(kemasHome));

        Offering found = db.offerings.findByProviderId(kemasHome.id()).orElseThrow();

        assertThat(found.jobs()).containsExactlyInAnyOrder("kitchen cleaning", "laundry folding", "bathroom cleaning");
        assertThat(found.tools()).containsExactly("vacuum cleaner");
        assertThat(found.cities()).containsExactlyInAnyOrder("Salak Tinggi", "Cyberjaya", "Putrajaya");
    }

    @Test
    @Tag("OFFER-2")
    @Tag("OFFER-3")
    @Tag("OFFER-6")
    @Tag("OFFER-7")
    @Tag("OFFER-8")
    @Tag("OFFER-9")
    void theRateTravelFeePolicyNoticeBufferAndMinimumsComeBack() {
        Provider kemasHome = db.savedKemasHome();
        Offering offering = kemasHomeOffering(kemasHome);
        offering.acceptWith(AcceptancePolicy.INSTANT, Duration.ofMinutes(75));
        offering.setBuffer(Duration.ofMinutes(45));
        offering.setMinimums(2, Duration.ofHours(3));
        db.offerings.save(offering);

        Offering found = db.offerings.findByProviderId(kemasHome.id()).orElseThrow();

        assertThat(found.hourlyRate()).isEqualTo(Money.ofRinggit(25));
        assertThat(found.travelFee()).isEqualTo(Money.ofRinggit(20));
        assertThat(found.policy()).isEqualTo(AcceptancePolicy.INSTANT);
        assertThat(found.minimumNotice()).isEqualTo(Duration.ofMinutes(75));
        assertThat(found.buffer()).isEqualTo(Duration.ofMinutes(45));
        assertThat(found.minimumHelpers()).isEqualTo(2);
        assertThat(found.minimumDuration()).isEqualTo(Duration.ofHours(3));
    }

    @Test
    @Tag("OFFER-4")
    void workingHoursComeBackDayByDayAndAreEmptyUntilSet() {
        Provider kemasHome = db.savedKemasHome();
        Offering offering = kemasHomeOffering(kemasHome);
        db.offerings.save(offering);
        assertThat(db.offerings.findByProviderId(kemasHome.id()).orElseThrow().workingHours()).isEmpty();

        WorkingHours hours = new WorkingHours(List.of(
                new WorkingDay(DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(18, 0)),
                new WorkingDay(DayOfWeek.SATURDAY, LocalTime.of(8, 30), LocalTime.of(13, 45))));
        offering.setWorkingHours(hours);
        db.offerings.save(offering);

        assertThat(db.offerings.findByProviderId(kemasHome.id()).orElseThrow().workingHours()).contains(hours);
    }

    @Test
    @Tag("OFFER-1")
    void savingAgainReplacesTheOffering() {
        Provider kemasHome = db.savedKemasHome();
        Offering offering = kemasHomeOffering(kemasHome);
        db.offerings.save(offering);

        offering.choose(Set.of("deep cleaning"), Set.of(), Set.of("Shah Alam"), presets);
        offering.setHourlyRate(Money.ofRinggit(30));
        db.offerings.save(offering);

        Offering found = db.offerings.findByProviderId(kemasHome.id()).orElseThrow();
        assertThat(found.jobs()).containsExactly("deep cleaning");
        assertThat(found.tools()).isEmpty();
        assertThat(found.cities()).containsExactly("Shah Alam");
        assertThat(found.hourlyRate()).isEqualTo(Money.ofRinggit(30));
    }

    @Test
    @Tag("FIND-1")
    void offeringsAreFoundByTheCitiesTheyCover() {
        Provider kemasHome = db.savedKemasHome();
        db.offerings.save(kemasHomeOffering(kemasHome));
        Person siti = CheckBuilder.siti().verifiedPerson();
        db.persons.save(siti);
        Provider shahAlamHome = db.savedProviderOf(siti, "Shah Alam Home", "google-siti");
        Offering shahAlam = Offering.start(shahAlamHome.id(), Money.ofRinggit(20));
        shahAlam.choose(Set.of("deep cleaning"), Set.of(), Set.of("Shah Alam", "Salak Tinggi"), presets);
        db.offerings.save(shahAlam);

        assertThat(db.offerings.findByCity("Salak Tinggi"))
                .extracting(Offering::providerId)
                .containsExactlyInAnyOrder(kemasHome.id(), shahAlamHome.id());
        assertThat(db.offerings.findByCity("Cyberjaya")).extracting(Offering::providerId).containsExactly(kemasHome.id());
        assertThat(db.offerings.findByCity("Shah Alam")).extracting(Offering::providerId).containsExactly(shahAlamHome.id());
        assertThat(db.offerings.findByCity("Johor Bahru")).isEmpty();
        assertThat(db.offerings.findByCity("Salak")).isEmpty();
        assertThat(db.offerings.findByCity("Salak Tinggi\"]; DROP TABLE offering; --")).isEmpty();
    }

    @Test
    void anOfferingThatIsNotSavedIsNotFound() {
        assertThat(db.offerings.findByProviderId(ProviderId.generate())).isEmpty();
    }
}
