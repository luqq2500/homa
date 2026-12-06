package com.homa.support.usecase;

import com.homa.support.domain.CustomerContact;
import com.homa.support.domain.Report;
import com.homa.support.domain.ReservationFacts;
import com.homa.support.domain.SupportCase;
import com.homa.support.usecase.dto.CaseViewRequest;
import com.homa.support.usecase.dto.CaseViewResponse;
import com.homa.support.usecase.exception.CaseNotFound;
import com.homa.support.usecase.port.in.CaseViewer;
import com.homa.support.usecase.port.out.CustomerContacts;
import com.homa.support.usecase.port.out.ReportRepository;
import com.homa.support.usecase.port.out.ReservationFactsRepository;
import com.homa.support.usecase.port.out.SupportCaseRepository;
import java.util.Optional;

public final class ViewCase implements CaseViewer {

    private final SupportCaseRepository cases;
    private final ReservationFactsRepository reservations;
    private final CustomerContacts customers;
    private final ReportRepository reports;

    public ViewCase(SupportCaseRepository cases, ReservationFactsRepository reservations, CustomerContacts customers, ReportRepository reports) {
        this.cases = cases;
        this.reservations = reservations;
        this.customers = customers;
        this.reports = reports;
    }

    @Override
    public CaseViewResponse view(CaseViewRequest request) {
        SupportCase supportCase = cases.find(request.caseId()).orElseThrow(() -> new CaseNotFound("No case " + request.caseId()));
        Optional<ReservationFacts> facts = supportCase.reservationId() == null ? Optional.empty() : reservations.find(supportCase.reservationId());
        Optional<CustomerContact> customer = facts.flatMap(f -> customers.find(f.customerId()));
        Optional<Report> report = supportCase.type() == SupportCase.Type.REPORT ? reports.find(supportCase.subjectId()) : Optional.empty();
        return new CaseViewResponse(
                supportCase.id(),
                supportCase.type().name(),
                supportCase.isClosed() ? "CLOSED" : "OPEN",
                supportCase.openedAt(),
                supportCase.outcome(),
                supportCase.closingNote(),
                facts.map(f -> new CaseViewResponse.Reservation(f.reservationId(), f.jobTime().start(), f.jobTime().end(), f.status(), f.cause(),
                        f.refundToCustomer(), f.earnedByProvider(), f.completionMedia())).orElse(null),
                customer.map(c -> new CaseViewResponse.Customer(c.customerId(), c.name(), c.phone(), c.address(), c.city(), c.arrivalNote())).orElse(null),
                facts.map(ReservationFacts::providerId).orElse(null),
                report.map(r -> new CaseViewResponse.Report(r.id(), r.filedBy().name(), r.category().name(), r.description(), r.media(),
                        r.answers().stream().map(a -> new CaseViewResponse.Answer(a.by().name(), a.text(), a.media(), a.answeredAt())).toList())).orElse(null));
    }
}
