package com.homa.payment.usecase;

import com.homa.payment.domain.Payment;
import com.homa.payment.usecase.dto.ExportPersonalDataRequest;
import com.homa.payment.usecase.dto.ExportPersonalDataResponse;
import com.homa.payment.usecase.port.in.PersonalDataExporter;
import com.homa.payment.usecase.port.out.PaymentRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Support collects what Payment holds about a customer: each payment made with their account, and what became of it. */
public final class SupportExportPaymentData implements PersonalDataExporter {

    private final PaymentRepository payments;

    public SupportExportPaymentData(PaymentRepository payments) {
        this.payments = payments;
    }

    @Override
    public ExportPersonalDataResponse export(ExportPersonalDataRequest request) {
        List<Map<String, Object>> held = new ArrayList<>();
        for (Payment payment : payments.findOfCustomer(request.account())) {
            Map<String, Object> described = new LinkedHashMap<>();
            described.put("checkoutId", payment.checkoutId().value());
            described.put("amountSen", payment.amount().sen());
            described.put("status", payment.status().name());
            described.put("confirmedAt", payment.confirmedAt().map(Object::toString).orElse(null));
            held.add(described);
        }
        return new ExportPersonalDataResponse(Map.of("payments", held));
    }
}
