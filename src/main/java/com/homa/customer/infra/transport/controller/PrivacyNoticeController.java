package com.homa.customer.infra.transport.controller;

import com.homa.customer.usecase.dto.ReadPrivacyNoticeResponse;
import com.homa.customer.usecase.port.in.PrivacyNoticeReader;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Homa's privacy notice, in Bahasa Malaysia and in English. Anyone can read it, signed in or not. */
@RestController
public class PrivacyNoticeController {

    private final PrivacyNoticeReader reader;

    public PrivacyNoticeController(PrivacyNoticeReader reader) {
        this.reader = reader;
    }

    @GetMapping("/privacy-notice")
    public ReadPrivacyNoticeResponse read() {
        return reader.read();
    }
}
