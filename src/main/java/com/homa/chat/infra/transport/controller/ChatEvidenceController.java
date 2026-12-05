package com.homa.chat.infra.transport.controller;

import com.homa.chat.usecase.dto.ReadChatEvidenceRequest;
import com.homa.chat.usecase.dto.ReadChatEvidenceResponse;
import com.homa.chat.usecase.port.in.ChatEvidenceReader;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Where Homa Support reads a reservation's chat as evidence. Only a Support agent gets through (CHAT-4). */
@RestController
@RequestMapping("/support/reservations")
public class ChatEvidenceController {

    private final ChatEvidenceReader reader;

    public ChatEvidenceController(ChatEvidenceReader reader) {
        this.reader = reader;
    }

    @GetMapping("/{reservationId}/chat")
    public ReadChatEvidenceResponse read(
            SignedInSupportAgent agent, @PathVariable("reservationId") String reservationId) {
        return reader.read(new ReadChatEvidenceRequest(reservationId));
    }
}
