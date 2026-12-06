package com.homa.customer.usecase;

import com.homa.customer.domain.Customer;
import com.homa.customer.domain.CustomerId;
import com.homa.customer.usecase.dto.ExportPersonalDataRequest;
import com.homa.customer.usecase.dto.ExportPersonalDataResponse;
import com.homa.customer.usecase.exception.CustomerNotFound;
import com.homa.customer.usecase.port.in.PersonalDataExporter;
import com.homa.customer.usecase.port.out.CustomerRepository;
import com.homa.customer.usecase.port.out.MediaStore;
import java.util.LinkedHashMap;
import java.util.Map;

/** Support collects what the Customer context holds about a customer: their profile and what they agreed to. */
public final class SupportExportCustomerData implements PersonalDataExporter {

    private final CustomerRepository customers;
    private final MediaStore media;

    public SupportExportCustomerData(CustomerRepository customers, MediaStore media) {
        this.customers = customers;
        this.media = media;
    }

    @Override
    public ExportPersonalDataResponse export(ExportPersonalDataRequest request) {
        Customer customer = customers.findById(new CustomerId(request.customerId()))
                .orElseThrow(() -> new CustomerNotFound("There is no customer " + request.customerId()));
        Map<String, Object> profile = new LinkedHashMap<>();
        profile.put("name", customer.name());
        profile.put("account", customer.account());
        profile.put("address", customer.address().address());
        profile.put("city", customer.address().city());
        profile.put("arrivalNote", customer.address().arrivalNote());
        profile.put("photo", customer.photo().map(photo -> media.viewUrl(photo.key())).orElse(null));
        profile.put("termsVersion", customer.terms().version());
        profile.put("termsAgreedAt", customer.terms().agreedAt().toString());
        return new ExportPersonalDataResponse(customer.id().value(), customer.account(), Map.of("profile", profile));
    }
}
