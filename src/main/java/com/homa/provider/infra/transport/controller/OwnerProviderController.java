package com.homa.provider.infra.transport.controller;

import com.homa.provider.usecase.dto.ChangePayoutAccountRequest;
import com.homa.provider.usecase.dto.ChangePayoutAccountResponse;
import com.homa.provider.usecase.dto.ConnectCalendarRequest;
import com.homa.provider.usecase.dto.EditOfferingRequest;
import com.homa.provider.usecase.dto.OnboardProviderRequest;
import com.homa.provider.usecase.dto.OnboardProviderResponse;
import com.homa.provider.usecase.dto.SetWorkingHoursRequest;
import com.homa.provider.usecase.port.in.CalendarConnector;
import com.homa.provider.usecase.port.in.OfferingEditor;
import com.homa.provider.usecase.port.in.PayoutAccountChanger;
import com.homa.provider.usecase.port.in.ProviderOnboarder;
import com.homa.provider.usecase.port.in.WorkingHoursSetter;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** What a signed-in owner does for the provider: open it, set what it offers, connect calendars, change the payout account. */
@RestController
@RequestMapping("/provider")
public class OwnerProviderController {

    public record OnboardBody(String providerName, String verificationId) {}

    public record OfferingBody(
            Set<String> jobs,
            Set<String> tools,
            Set<String> cities,
            long hourlyRateSen,
            long travelFeeSen,
            String acceptancePolicy,
            Integer minimumNoticeMinutes,
            Integer bufferMinutes,
            Integer minimumHelpers,
            Integer minimumDurationMinutes) {}

    public record WorkingHoursBody(List<SetWorkingHoursRequest.Day> days) {}

    public record CalendarBody(String authorizationCode) {}

    public record PayoutAccountBody(String accountToken) {}

    private final ProviderOnboarder onboarder;
    private final OfferingEditor offerings;
    private final WorkingHoursSetter workingHours;
    private final CalendarConnector calendars;
    private final PayoutAccountChanger payoutAccounts;

    public OwnerProviderController(
            ProviderOnboarder onboarder,
            OfferingEditor offerings,
            WorkingHoursSetter workingHours,
            CalendarConnector calendars,
            PayoutAccountChanger payoutAccounts) {
        this.onboarder = onboarder;
        this.offerings = offerings;
        this.workingHours = workingHours;
        this.calendars = calendars;
        this.payoutAccounts = payoutAccounts;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OnboardProviderResponse onboard(SignedInOwner owner, @RequestBody OnboardBody body) {
        return onboarder.onboard(new OnboardProviderRequest(
                owner.signInProvider(), owner.signInSubject(), body.providerName(), body.verificationId()));
    }

    @PutMapping("/offering")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void editOffering(SignedInOwner owner, @RequestBody OfferingBody body) {
        offerings.edit(new EditOfferingRequest(
                owner.signInProvider(),
                owner.signInSubject(),
                body.jobs(),
                body.tools(),
                body.cities(),
                body.hourlyRateSen(),
                body.travelFeeSen(),
                body.acceptancePolicy(),
                body.minimumNoticeMinutes(),
                body.bufferMinutes(),
                body.minimumHelpers(),
                body.minimumDurationMinutes()));
    }

    @PutMapping("/working-hours")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setWorkingHours(SignedInOwner owner, @RequestBody WorkingHoursBody body) {
        workingHours.set(new SetWorkingHoursRequest(owner.signInProvider(), owner.signInSubject(), body.days()));
    }

    @PostMapping("/calendars")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void connectCalendar(SignedInOwner owner, @RequestBody CalendarBody body) {
        calendars.connect(
                new ConnectCalendarRequest(owner.signInProvider(), owner.signInSubject(), body.authorizationCode()));
    }

    @PutMapping("/payout-account")
    public ChangePayoutAccountResponse changePayoutAccount(SignedInOwner owner, @RequestBody PayoutAccountBody body) {
        return payoutAccounts.change(
                new ChangePayoutAccountRequest(owner.signInProvider(), owner.signInSubject(), body.accountToken()));
    }
}
