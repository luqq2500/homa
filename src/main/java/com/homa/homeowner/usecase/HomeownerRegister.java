package com.homa.homeowner.usecase;

import com.homa.homeowner.domain.HomeAddress;
import com.homa.homeowner.domain.Homeowner;
import com.homa.homeowner.domain.HomeownerId;
import com.homa.homeowner.domain.PhotoRef;
import com.homa.homeowner.domain.TermsAgreement;
import com.homa.homeowner.usecase.dto.RegisterHomeownerRequest;
import com.homa.homeowner.usecase.dto.RegisterHomeownerResponse;
import com.homa.homeowner.usecase.exception.HomeownerAlreadyRegistered;
import com.homa.homeowner.usecase.exception.TermsNotAgreed;
import com.homa.homeowner.usecase.port.in.HomeownerRegistrar;
import com.homa.homeowner.usecase.port.out.HomeownerIEPublisher;
import com.homa.homeowner.usecase.port.out.HomeownerRepository;
import com.homa.ie.events.HomeownerProfileChangedIE;
import java.time.Clock;
import java.util.UUID;

/** A person signs in with Google or Apple and registers as a homeowner (RES-1, RES-2). */
public final class HomeownerRegister implements HomeownerRegistrar {

    private final HomeownerRepository homeowners;
    private final HomeownerIEPublisher publisher;
    private final Clock clock;
    private final String currentTermsVersion;

    /** {@code currentTermsVersion} is the version of the Terms of Service a new homeowner must agree to. */
    public HomeownerRegister(
            HomeownerRepository homeowners, HomeownerIEPublisher publisher, Clock clock, String currentTermsVersion) {
        this.homeowners = homeowners;
        this.publisher = publisher;
        this.clock = clock;
        this.currentTermsVersion = currentTermsVersion;
    }

    @Override
    public RegisterHomeownerResponse register(RegisterHomeownerRequest request) {
        if (homeowners.findByAccount(request.account()).isPresent()) {
            throw new HomeownerAlreadyRegistered("This Google or Apple account already has a homeowner account");
        }
        if (!currentTermsVersion.equals(request.agreedTermsVersion())) {
            throw new TermsNotAgreed("Agree to the Terms of Service, version " + currentTermsVersion);
        }
        Homeowner homeowner = Homeowner.register(
                HomeownerId.generate(),
                request.account(),
                request.name(),
                new HomeAddress(request.address(), request.city(), request.arrivalNote()),
                request.photoKey() == null ? null : new PhotoRef(request.photoKey()),
                new TermsAgreement(request.agreedTermsVersion(), clock.instant()));
        homeowners.save(homeowner);
        publisher.publish(new HomeownerProfileChangedIE(
                UUID.randomUUID().toString(),
                clock.instant(),
                homeowner.id().value(),
                homeowner.account(),
                homeowner.address().address(),
                homeowner.address().city(),
                homeowner.address().arrivalNote()));
        return new RegisterHomeownerResponse(homeowner.id().value());
    }
}
