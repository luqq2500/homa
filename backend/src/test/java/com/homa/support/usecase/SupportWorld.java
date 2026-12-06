package com.homa.support.usecase;

import com.homa.ie.port.IntegrationEvent;
import com.homa.kernel.MalaysiaTime;
import com.homa.kernel.TimeInterval;
import com.homa.support.domain.CustomerContact;
import com.homa.support.domain.Report;
import com.homa.support.domain.ReservationFacts;
import com.homa.support.domain.SupportCase;
import com.homa.support.domain.Suspension;
import com.homa.support.usecase.port.out.CustomerContacts;
import com.homa.support.usecase.port.out.LiveMediaStore;
import com.homa.support.usecase.port.out.ReportRepository;
import com.homa.support.usecase.port.out.ReservationFactsRepository;
import com.homa.support.usecase.port.out.SupportCaseRepository;
import com.homa.support.usecase.port.out.SupportIEPublisher;
import com.homa.support.usecase.port.out.SupportMailer;
import com.homa.support.usecase.port.out.SupportNotifier;
import com.homa.support.usecase.port.out.SupportUsers;
import com.homa.support.usecase.port.out.SuspensionRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** In-memory fakes of every out-port of the Support context, a clock the test can move, and the Example setup. */
final class SupportWorld {

    static Instant at(int day, int hour, int minute) {
        return LocalDateTime.of(2026, 12, day, hour, minute).atZone(MalaysiaTime.ZONE).toInstant();
    }

    /** Saturday 10:10, when Aisyah reports a Provider No Show. */
    Instant now = at(12, 10, 10);

    final Clock clock = new Clock() {
        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    };

    final Set<String> supportEmails = new HashSet<>(Set.of("homa.helpsupport@gmail.com"));
    final Map<String, Report> reports = new LinkedHashMap<>();
    final Map<String, SupportCase> cases = new LinkedHashMap<>();
    final Map<String, Suspension> suspensions = new LinkedHashMap<>();
    final Map<String, ReservationFacts> reservations = new LinkedHashMap<>();
    final Map<String, CustomerContact> customers = new LinkedHashMap<>();
    final Set<String> liveMedia = new HashSet<>();
    int reportLookups;
    final List<String> emails = new ArrayList<>();
    final List<String> notices = new ArrayList<>();
    final List<IntegrationEvent> events = new ArrayList<>();

    final SupportUsers users = supportEmails::contains;
    final ReportRepository reportRepository = new ReportRepository() {
        @Override
        public void save(Report report) {
            reports.put(report.id(), report);
        }

        @Override
        public Optional<Report> find(String reportId) {
            reportLookups++;
            return Optional.ofNullable(reports.get(reportId));
        }
    };
    final SupportCaseRepository caseRepository = new SupportCaseRepository() {
        @Override
        public void save(SupportCase supportCase) {
            cases.put(supportCase.id(), supportCase);
        }

        @Override
        public Optional<SupportCase> find(String caseId) {
            return Optional.ofNullable(cases.get(caseId));
        }

        @Override
        public Optional<SupportCase> findBySubject(String subjectId) {
            return cases.values().stream().filter(c -> c.subjectId().equals(subjectId)).findFirst();
        }

        @Override
        public List<SupportCase> open() {
            return cases.values().stream().filter(c -> !c.isClosed()).toList();
        }
    };
    final SuspensionRepository suspensionRepository = new SuspensionRepository() {
        @Override
        public void save(Suspension suspension) {
            suspensions.put(suspension.id(), suspension);
        }

        @Override
        public Optional<Suspension> find(String suspensionId) {
            return Optional.ofNullable(suspensions.get(suspensionId));
        }

        @Override
        public Optional<Suspension> activeOf(String providerId) {
            return suspensions.values().stream().filter(s -> s.providerId().equals(providerId) && s.isActive()).findFirst();
        }

        @Override
        public List<Suspension> active() {
            return suspensions.values().stream().filter(Suspension::isActive).toList();
        }
    };
    final ReservationFactsRepository reservationRepository = new ReservationFactsRepository() {
        @Override
        public void save(ReservationFacts facts) {
            reservations.put(facts.reservationId(), facts);
        }

        @Override
        public Optional<ReservationFacts> find(String reservationId) {
            java.util.Objects.requireNonNull(reservationId, "a case without a reservation has none to look up");
            return Optional.ofNullable(reservations.get(reservationId));
        }
    };
    final CustomerContacts customerContacts = new CustomerContacts() {
        @Override
        public void save(CustomerContact contact) {
            customers.put(contact.customerId(), contact);
        }

        @Override
        public Optional<CustomerContact> find(String customerId) {
            return Optional.ofNullable(customers.get(customerId));
        }

        @Override
        public void delete(String customerId) {
            customers.remove(customerId);
        }
    };
    final LiveMediaStore liveMediaStore = liveMedia::containsAll;
    final SupportMailer mailer = c -> emails.add(c.type() + " " + c.id());
    final SupportNotifier notifier = new SupportNotifier() {
        @Override
        public void otherSideToldOfReport(Report report) {
            notices.add("other side told of report " + report.id() + " (" + report.otherSide() + ")");
        }

        @Override
        public void bothToldReportResolved(Report report) {
            notices.add("both told report resolved " + report.id());
        }

        @Override
        public void bothToldCaseClosed(SupportCase supportCase) {
            notices.add("both told case closed " + supportCase.id());
        }

        @Override
        public void providerToldSuspended(String providerId) {
            notices.add("provider told suspended " + providerId);
        }
    };
    final SupportIEPublisher publisher = events::add;
    final CaseOpener caseOpener = new CaseOpener(caseRepository, mailer, clock);

    /** Aisyah's Saturday reservation of Kemas Home, with its Protection Window until Sunday 14:00, and Aisyah's details. */
    SupportWorld() {
        reservations.put("res-1", ReservationFacts.requested("res-1", "aisyah", "kemas-home", new TimeInterval(at(12, 10, 0), at(12, 14, 0)), at(13, 14, 0)));
        customers.put("aisyah", new CustomerContact("aisyah", "Aisyah", "012-345 6789", "12 Jalan Salak, Salak Tinggi", "Salak Tinggi", "Guardhouse: say unit B-12-3"));
    }

    <T extends IntegrationEvent> List<T> published(Class<T> type) {
        return events.stream().filter(type::isInstance).map(type::cast).toList();
    }

    <T extends IntegrationEvent> T onlyPublished(Class<T> type) {
        List<T> found = published(type);
        if (found.size() != 1) {
            throw new AssertionError("Expected one " + type.getSimpleName() + " but found " + found.size() + ": " + events);
        }
        return found.get(0);
    }
}
