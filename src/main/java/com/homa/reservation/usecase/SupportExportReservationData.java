package com.homa.reservation.usecase;

import com.homa.reservation.domain.CustomerId;
import com.homa.reservation.domain.Reservation;
import com.homa.reservation.usecase.dto.ExportPersonalDataRequest;
import com.homa.reservation.usecase.dto.ExportPersonalDataResponse;
import com.homa.reservation.usecase.port.in.PersonalDataExporter;
import com.homa.reservation.usecase.port.out.CustomerProfileRepository;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Support collects what Reservation holds about a customer: the address on their profile and each of their reservations. */
public final class SupportExportReservationData implements PersonalDataExporter {

    private final CustomerProfileRepository profiles;
    private final ReservationRepository reservations;

    public SupportExportReservationData(CustomerProfileRepository profiles, ReservationRepository reservations) {
        this.profiles = profiles;
        this.reservations = reservations;
    }

    @Override
    public ExportPersonalDataResponse export(ExportPersonalDataRequest request) {
        CustomerId customer = new CustomerId(request.customerId());
        Map<String, Object> data = new LinkedHashMap<>();
        profiles.find(customer).ifPresent(profile -> {
            Map<String, Object> address = new LinkedHashMap<>();
            address.put("address", profile.address().address());
            address.put("city", profile.address().city());
            address.put("arrivalNote", profile.address().arrivalNote());
            data.put("profile", address);
        });
        List<Map<String, Object>> held = new ArrayList<>();
        for (Reservation reservation : reservations.findOfCustomer(customer)) {
            held.add(describe(reservation));
        }
        data.put("reservations", held);
        return new ExportPersonalDataResponse(data);
    }

    private static Map<String, Object> describe(Reservation reservation) {
        Map<String, Object> described = new LinkedHashMap<>();
        described.put("reservationId", reservation.id().value());
        described.put("providerId", reservation.checkout().providerId().value());
        described.put("status", reservation.status().name());
        described.put("jobStart", reservation.checkout().job().start().toString());
        described.put("jobEnd", reservation.checkout().job().end().toString());
        described.put("address", reservation.checkout().address().address());
        described.put("city", reservation.checkout().address().city());
        described.put("arrivalNote", reservation.checkout().address().arrivalNote());
        described.put("afterPhotos", reservation.afterPhotos());
        described.put("totalSen", reservation.total().sen());
        return described;
    }
}
