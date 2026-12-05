package com.homa.app;

import com.homa.customer.infra.security.CustomerAccessDenied;
import com.homa.customer.infra.transport.CustomerExceptionHandler;
import com.homa.customer.infra.transport.controller.SignedInStaff;
import com.homa.customer.usecase.dto.ExportPersonalDataRequest;
import com.homa.customer.usecase.dto.ExportPersonalDataResponse;
import com.homa.customer.usecase.exception.CustomerNotFound;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * The one export endpoint of the admin console: it answers a customer's request for the personal data Homa holds about
 * them by asking each context that holds some, and putting what they say side by side (Compliance). The contexts never
 * see each other: only this composition root knows them all. Customer answers first, because it knows the customer's
 * account, which Payment knows them by.
 */
@RestController
class PersonalDataExportController {

    private final com.homa.customer.usecase.port.in.PersonalDataExporter customer;
    private final com.homa.reservation.usecase.port.in.PersonalDataExporter reservation;
    private final com.homa.chat.usecase.port.in.PersonalDataExporter chat;
    private final com.homa.support.usecase.port.in.PersonalDataExporter support;
    private final com.homa.feedback.usecase.port.in.PersonalDataExporter feedback;
    private final com.homa.payment.usecase.port.in.PersonalDataExporter payment;

    PersonalDataExportController(
            com.homa.customer.usecase.port.in.PersonalDataExporter customer,
            com.homa.reservation.usecase.port.in.PersonalDataExporter reservation,
            com.homa.chat.usecase.port.in.PersonalDataExporter chat,
            com.homa.support.usecase.port.in.PersonalDataExporter support,
            com.homa.feedback.usecase.port.in.PersonalDataExporter feedback,
            com.homa.payment.usecase.port.in.PersonalDataExporter payment) {
        this.customer = customer;
        this.reservation = reservation;
        this.chat = chat;
        this.support = support;
        this.feedback = feedback;
        this.payment = payment;
    }

    @GetMapping("/support/customers/{customerId}/personal-data")
    Map<String, Object> export(SignedInStaff staff, @PathVariable("customerId") String customerId) {
        ExportPersonalDataResponse theCustomer = customer.export(new ExportPersonalDataRequest(customerId));
        Map<String, Object> everything = new LinkedHashMap<>();
        everything.put("customer", theCustomer.data());
        everything.put(
                "reservation",
                reservation
                        .export(new com.homa.reservation.usecase.dto.ExportPersonalDataRequest(customerId))
                        .data());
        everything.put(
                "chat", chat.export(new com.homa.chat.usecase.dto.ExportPersonalDataRequest(customerId)).data());
        everything.put(
                "support",
                support.export(new com.homa.support.usecase.dto.ExportPersonalDataRequest(customerId)).data());
        everything.put(
                "feedback",
                feedback.export(new com.homa.feedback.usecase.dto.ExportPersonalDataRequest(customerId)).data());
        everything.put(
                "payment",
                payment.export(new com.homa.payment.usecase.dto.ExportPersonalDataRequest(theCustomer.account()))
                        .data());
        return everything;
    }

    @ExceptionHandler(CustomerNotFound.class)
    ResponseEntity<CustomerExceptionHandler.Problem> notFound(CustomerNotFound e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new CustomerExceptionHandler.Problem(e.getMessage()));
    }

    @ExceptionHandler(CustomerAccessDenied.class)
    ResponseEntity<CustomerExceptionHandler.Problem> forbidden(CustomerAccessDenied e) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(new CustomerExceptionHandler.Problem(e.getMessage()));
    }
}
