package com.homa.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DependencyRulesTest {

    @ParameterizedTest(name = "{0} -> {1}: {2}")
    @CsvSource({
        // kernel: the JDK only
        "com.homa.kernel.Money,                  java.time.Instant,                         true",
        "com.homa.kernel.Money,                  int,                                       true",
        "com.homa.kernel.Money,                  com.homa.kernel.TimeInterval,              true",
        "com.homa.kernel.Money,                  com.homa.ie.port.IntegrationEvent,         false",
        "com.homa.kernel.Money,                  com.homa.reservation.domain.Reservation,   false",
        "com.homa.kernel.Money,                  org.springframework.stereotype.Component,  false",
        // ie: kernel
        "com.homa.ie.port.IntegrationEvent,      com.homa.kernel.Money,                     true",
        "com.homa.ie.port.IntegrationEvent,      com.homa.ie.events.Anything,               true",
        "com.homa.ie.port.IntegrationEvent,      java.util.UUID,                            true",
        "com.homa.ie.port.IntegrationEvent,      com.homa.reservation.domain.Reservation,   false",
        "com.homa.ie.port.IntegrationEvent,      com.homa.shared.push.Push,                 false",
        "com.homa.ie.port.IntegrationEvent,      com.fasterxml.jackson.databind.JsonNode,   false",
        // domain: kernel and its own domain
        "com.homa.reservation.domain.Reservation, com.homa.kernel.Money,                    true",
        "com.homa.reservation.domain.Reservation, com.homa.reservation.domain.exception.E,  true",
        "com.homa.reservation.domain.Reservation, java.util.List,                           true",
        "com.homa.reservation.domain.Reservation, com.homa.reservation.usecase.Starter,     false",
        "com.homa.reservation.domain.Reservation, com.homa.reservation.infra.Repo,          false",
        "com.homa.reservation.domain.Reservation, com.homa.ie.events.Anything,              false",
        "com.homa.reservation.domain.Reservation, com.homa.shared.push.Push,                false",
        "com.homa.reservation.domain.Reservation, com.homa.payment.domain.Payment,          false",
        "com.homa.reservation.domain.Reservation, com.homa.app.Main,                        false",
        "com.homa.reservation.domain.Reservation, jakarta.persistence.Entity,               false",
        // usecase: kernel, ie, its own domain and usecase
        "com.homa.reservation.usecase.Starter,   com.homa.reservation.domain.Reservation,   true",
        "com.homa.reservation.usecase.Starter,   com.homa.reservation.usecase.port.out.R,   true",
        "com.homa.reservation.usecase.Starter,   com.homa.kernel.Money,                     true",
        "com.homa.reservation.usecase.Starter,   com.homa.ie.events.Anything,               true",
        "com.homa.reservation.usecase.Starter,   java.time.Clock,                           true",
        "com.homa.reservation.usecase.Starter,   com.homa.reservation.infra.Repo,           false",
        "com.homa.reservation.usecase.Starter,   com.homa.payment.domain.Payment,           false",
        "com.homa.reservation.usecase.Starter,   com.homa.payment.usecase.port.in.Payer,    false",
        "com.homa.reservation.usecase.Starter,   com.homa.shared.push.Push,                 false",
        "com.homa.reservation.usecase.Starter,   org.springframework.stereotype.Service,    false",
        // infra: kernel, ie, shared, frameworks, and its own domain, usecase and infra
        "com.homa.reservation.infra.Repo,        com.homa.reservation.domain.Reservation,   true",
        "com.homa.reservation.infra.Repo,        com.homa.reservation.usecase.port.out.R,   true",
        "com.homa.reservation.infra.Repo,        com.homa.reservation.infra.Other,          true",
        "com.homa.reservation.infra.Repo,        com.homa.kernel.Money,                     true",
        "com.homa.reservation.infra.Repo,        com.homa.ie.events.Anything,               true",
        "com.homa.reservation.infra.Repo,        com.homa.shared.push.Push,                 true",
        "com.homa.reservation.infra.Repo,        org.springframework.stereotype.Repository, true",
        "com.homa.reservation.infra.Repo,        com.homa.payment.infra.Other,              false",
        "com.homa.reservation.infra.Repo,        com.homa.payment.usecase.port.in.Payer,    false",
        "com.homa.reservation.infra.Repo,        com.homa.app.Main,                         false",
        // shared: kernel, ie, itself and frameworks
        "com.homa.shared.push.Push,              com.homa.kernel.Money,                     true",
        "com.homa.shared.push.Push,              com.homa.ie.port.IntegrationEvent,         true",
        "com.homa.shared.push.Push,              com.homa.shared.outbox.Outbox,             true",
        "com.homa.shared.push.Push,              org.springframework.stereotype.Component,  true",
        "com.homa.shared.push.Push,              com.homa.reservation.domain.Reservation,   false",
        "com.homa.shared.push.Push,              com.homa.app.Main,                         false",
        // app: everything
        "com.homa.app.Main,                      com.homa.reservation.infra.Repo,           true",
        "com.homa.app.Main,                      com.homa.payment.usecase.port.in.Payer,    true",
        "com.homa.app.Main,                      org.springframework.boot.SpringApplication, true",
        // a context class in no layer imports nothing from Homa but the JDK still
        "com.homa.reservation.Stray,             com.homa.kernel.Money,                     false",
        "com.homa.reservation.Stray,             com.homa.reservation.domain.Reservation,   false",
    })
    void allowsTheImportsTheAllowlistGives(String from, String to, boolean allowed) {
        assertThat(DependencyRules.allows(from, to)).isEqualTo(allowed);
    }

    @ParameterizedTest(name = "{0} -> {1}: {2}")
    @CsvSource({
        "com.homa.reservation.infra.transport.controller.C, com.homa.reservation.usecase.port.in.Starter,           true",
        "com.homa.reservation.infra.transport.controller.C, com.homa.reservation.usecase.dto.StartRequest,          true",
        "com.homa.reservation.infra.transport.controller.C, com.homa.reservation.infra.transport.controller.Other,  true",
        "com.homa.reservation.infra.transport.controller.C, org.springframework.web.bind.annotation.RestController, true",
        "com.homa.reservation.infra.transport.controller.C, java.util.List,                                         true",
        "com.homa.reservation.infra.transport.controller.C, com.homa.reservation.usecase.HomeownerStartCheckout,    false",
        "com.homa.reservation.infra.transport.controller.C, com.homa.reservation.domain.Reservation,                false",
        "com.homa.reservation.infra.transport.controller.C, com.homa.reservation.usecase.port.out.Repository,       false",
        "com.homa.reservation.infra.transport.controller.C, com.homa.reservation.infra.persistent.Repo,             false",
        "com.homa.reservation.infra.transport.controller.C, com.homa.kernel.Money,                                  false",
        "com.homa.reservation.infra.transport.controller.C, com.homa.payment.usecase.port.in.Payer,                 false",
    })
    void aControllerMayUseOnlyItsContextsPortInAndDto(String controller, String to, boolean allowed) {
        assertThat(DependencyRules.controllerAllows(controller, to)).isEqualTo(allowed);
    }

    @ParameterizedTest(name = "{0} is a context: {1}")
    @CsvSource({
        "com.homa.kernel.Money,                     false",
        "com.homa.ie.port.IntegrationEvent,         false",
        "com.homa.shared.push.Push,                 false",
        "com.homa.app.Main,                         false",
        "com.homa.reservation.domain.Reservation,   true",
        "com.homa.reservation.Stray,                true",
    })
    void onlyTheModulesOutsideTheListAreContexts(String className, boolean context) {
        assertThat(DependencyRules.placeOf(className).isContext()).isEqualTo(context);
    }

    @ParameterizedTest(name = "{0} is in layer {1}")
    @CsvSource(
            value = {
                "com.homa.reservation.domain.Reservation | domain",
                "com.homa.reservation.usecase.port.in.Starter | usecase",
                "com.homa.reservation.infra.persistent.Repo | infra",
                "com.homa.reservation.Stray | null",
                "com.homa.reservation.misc.Thing | null",
            },
            delimiter = '|',
            nullValues = "null")
    void aContextClassIsInTheLayerNamedAfterItsContext(String className, String layer) {
        assertThat(DependencyRules.placeOf(className).layer()).isEqualTo(layer);
    }
}
