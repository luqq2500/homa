package com.homa.provider.infra.transport.controller;

import com.homa.provider.usecase.dto.RevealIdentityNumberRequest;
import com.homa.provider.usecase.dto.RevealIdentityNumberResponse;
import com.homa.provider.usecase.port.in.IdentityNumberRevealer;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Where Support reads a person's MyKad or MyPR number. Reading it is a POST because every read is recorded (SETUP-6). */
@RestController
@RequestMapping("/support/persons")
public class SupportIdentityController {

    private final IdentityNumberRevealer revealer;

    public SupportIdentityController(IdentityNumberRevealer revealer) {
        this.revealer = revealer;
    }

    @PostMapping("/{personId}/identity-number-views")
    public RevealIdentityNumberResponse reveal(
            SignedInSupportAgent agent, @PathVariable("personId") String personId) {
        return revealer.reveal(new RevealIdentityNumberRequest(agent.agentId(), personId));
    }
}
