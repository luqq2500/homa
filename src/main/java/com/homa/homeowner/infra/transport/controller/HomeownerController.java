package com.homa.homeowner.infra.transport.controller;

import com.homa.homeowner.usecase.dto.RegisterHomeownerRequest;
import com.homa.homeowner.usecase.dto.RegisterHomeownerResponse;
import com.homa.homeowner.usecase.port.in.HomeownerRegistrar;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** A person who signed in with Google or Apple registers as a homeowner. */
@RestController
@RequestMapping("/homeowner")
public class HomeownerController {

    public record RegisterBody(
            String name, String address, String city, String arrivalNote, String photoKey, String agreedTermsVersion) {}

    private final HomeownerRegistrar registrar;

    public HomeownerController(HomeownerRegistrar registrar) {
        this.registrar = registrar;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RegisterHomeownerResponse register(SignedInHomeowner signedIn, @RequestBody RegisterBody body) {
        return registrar.register(new RegisterHomeownerRequest(
                signedIn.account(),
                body.name(),
                body.address(),
                body.city(),
                body.arrivalNote(),
                body.photoKey(),
                body.agreedTermsVersion()));
    }
}
