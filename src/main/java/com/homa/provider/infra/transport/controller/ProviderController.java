package com.homa.provider.infra.transport.controller;

import com.homa.provider.usecase.dto.ChangePayoutAccountRequest;
import com.homa.provider.usecase.dto.ChangePayoutAccountResponse;
import com.homa.provider.usecase.dto.CloseAccountRequest;
import com.homa.provider.usecase.dto.ConnectCalendarRequest;
import com.homa.provider.usecase.dto.EditOfferingRequest;
import com.homa.provider.usecase.dto.OnboardProviderRequest;
import com.homa.provider.usecase.dto.OnboardProviderResponse;
import com.homa.provider.usecase.dto.SetWorkingHoursRequest;
import com.homa.provider.usecase.port.in.CalendarConnector;
import com.homa.provider.usecase.port.in.OfferingEditor;
import com.homa.provider.usecase.port.in.PayoutAccountChanger;
import com.homa.provider.usecase.port.in.ProviderCloser;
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

/** What a signed-in provider does with their own account: open it, set what it offers, connect calendars, change the payout account, close it. */
@RestController
@RequestMapping("/provider")
public class ProviderController {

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
    private final ProviderCloser closer;

    public ProviderController(
            ProviderOnboarder onboarder,
            OfferingEditor offerings,
            WorkingHoursSetter workingHours,
            CalendarConnector calendars,
            PayoutAccountChanger payoutAccounts,
            ProviderCloser closer) {
        this.onboarder = onboarder;
        this.offerings = offerings;
        this.workingHours = workingHours;
        this.calendars = calendars;
        this.payoutAccounts = payoutAccounts;
        this.closer = closer;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OnboardProviderResponse onboard(SignedInProvider provider, @RequestBody OnboardBody body) {
        return onboarder.onboard(new OnboardProviderRequest(
                provider.signInProvider(), provider.signInSubject(), body.providerName(), body.verificationId()));
    }

    @PutMapping("/offering")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void editOffering(SignedInProvider provider, @RequestBody OfferingBody body) {
        offerings.edit(new EditOfferingRequest(
                provider.signInProvider(),
                provider.signInSubject(),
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
    public void setWorkingHours(SignedInProvider provider, @RequestBody WorkingHoursBody body) {
        workingHours.set(new SetWorkingHoursRequest(provider.signInProvider(), provider.signInSubject(), body.days()));
    }

    @PostMapping("/calendars")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void connectCalendar(SignedInProvider provider, @RequestBody CalendarBody body) {
        calendars.connect(
                new ConnectCalendarRequest(provider.signInProvider(), provider.signInSubject(), body.authorizationCode()));
    }

    @PostMapping("/close")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void close(SignedInProvider provider) {
        closer.close(new CloseAccountRequest(provider.signInProvider(), provider.signInSubject()));
    }

    @PutMapping("/payout-account")
    public ChangePayoutAccountResponse changePayoutAccount(SignedInProvider provider, @RequestBody PayoutAccountBody body) {
        return payoutAccounts.change(
                new ChangePayoutAccountRequest(provider.signInProvider(), provider.signInSubject(), body.accountToken()));
    }
}
