package com.homa.support.infra.transport.controller;

import com.homa.support.usecase.dto.ConfirmNoShowRequest;
import com.homa.support.usecase.dto.ConfirmNoShowResponse;
import com.homa.support.usecase.dto.LiftSuspensionRequest;
import com.homa.support.usecase.dto.LiftSuspensionResponse;
import com.homa.support.usecase.dto.ResolveReportRequest;
import com.homa.support.usecase.dto.ResolveReportResponse;
import com.homa.support.usecase.dto.ReviewProviderRequest;
import com.homa.support.usecase.dto.ReviewProviderResponse;
import com.homa.support.usecase.dto.SuspendProviderRequest;
import com.homa.support.usecase.dto.SuspendProviderResponse;
import com.homa.support.usecase.port.in.NoShowConfirmer;
import com.homa.support.usecase.port.in.ProviderReviewer;
import com.homa.support.usecase.port.in.ProviderSuspender;
import com.homa.support.usecase.port.in.ReportResolver;
import com.homa.support.usecase.port.in.SuspensionLifter;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Where Homa Support settles reports and decides on suspensions. Only a Support agent gets through. */
@RestController
@RequestMapping("/support")
public class SupportController {

    public record ResolutionBody(String resolution) {}

    public record SuspensionBody(String reason) {}

    private final ReportResolver resolver;
    private final NoShowConfirmer noShowConfirmer;
    private final ProviderReviewer reviewer;
    private final ProviderSuspender suspender;
    private final SuspensionLifter lifter;

    public SupportController(
            ReportResolver resolver,
            NoShowConfirmer noShowConfirmer,
            ProviderReviewer reviewer,
            ProviderSuspender suspender,
            SuspensionLifter lifter) {
        this.resolver = resolver;
        this.noShowConfirmer = noShowConfirmer;
        this.reviewer = reviewer;
        this.suspender = suspender;
        this.lifter = lifter;
    }

    @PostMapping("/reports/{reportId}/resolution")
    public ResolveReportResponse resolve(
            SignedInSupportAgent agent, @PathVariable("reportId") String reportId, @RequestBody ResolutionBody body) {
        return resolver.resolve(new ResolveReportRequest(reportId, body.resolution()));
    }

    @PostMapping("/reports/{reportId}/no-show")
    public ConfirmNoShowResponse confirmNoShow(SignedInSupportAgent agent, @PathVariable("reportId") String reportId) {
        return noShowConfirmer.confirm(new ConfirmNoShowRequest(reportId));
    }

    @GetMapping("/providers/{providerId}")
    public ReviewProviderResponse review(SignedInSupportAgent agent, @PathVariable("providerId") String providerId) {
        return reviewer.review(new ReviewProviderRequest(providerId));
    }

    @PutMapping("/providers/{providerId}/suspension")
    public SuspendProviderResponse suspend(
            SignedInSupportAgent agent, @PathVariable("providerId") String providerId, @RequestBody SuspensionBody body) {
        return suspender.suspend(new SuspendProviderRequest(providerId, body.reason()));
    }

    @DeleteMapping("/providers/{providerId}/suspension")
    public LiftSuspensionResponse lift(SignedInSupportAgent agent, @PathVariable("providerId") String providerId) {
        return lifter.lift(new LiftSuspensionRequest(providerId));
    }
}
