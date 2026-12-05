package com.homa.chat.usecase;

import com.homa.chat.domain.Chat;
import com.homa.chat.domain.CustomerId;
import com.homa.chat.domain.ProviderId;
import com.homa.chat.usecase.dto.StartEnquiryRequest;
import com.homa.chat.usecase.dto.StartEnquiryResponse;
import com.homa.chat.usecase.exception.CustomerNotRegistered;
import com.homa.chat.usecase.exception.ProviderNotFound;
import com.homa.chat.usecase.port.in.EnquiryStarter;
import com.homa.chat.usecase.port.out.ChatRepository;
import com.homa.chat.usecase.port.out.CustomerDirectory;
import com.homa.chat.usecase.port.out.ProviderDirectory;
import java.time.Clock;

/**
 * A customer asks a provider something before reserving. The customer has one Enquiry with a provider, which stays
 * open, so asking again returns it (CHAT-1).
 */
public final class CustomerStartEnquiry implements EnquiryStarter {

    private final ChatRepository chats;
    private final CustomerDirectory customers;
    private final ProviderDirectory providers;
    private final Clock clock;

    public CustomerStartEnquiry(
            ChatRepository chats, CustomerDirectory customers, ProviderDirectory providers, Clock clock) {
        this.chats = chats;
        this.customers = customers;
        this.providers = providers;
        this.clock = clock;
    }

    @Override
    public StartEnquiryResponse start(StartEnquiryRequest request) {
        CustomerId customer = customers.findByAccount(request.account())
                .orElseThrow(() -> new CustomerNotRegistered("Register as a customer before you start a chat"));
        ProviderId provider = askableProvider(request.providerId());
        Chat enquiry = chats.findEnquiry(customer, provider).orElseGet(() -> opened(customer, provider));
        return new StartEnquiryResponse(
                enquiry.id().value(), enquiry.kind().name(), enquiry.isOpen(clock.instant()), Chat.OFF_PLATFORM_REMINDER);
    }

    private ProviderId askableProvider(String providerId) {
        return providers.find(new ProviderId(providerId))
                .filter(ProviderDirectory.Entry::reservable)
                .map(ProviderDirectory.Entry::id)
                .orElseThrow(() -> new ProviderNotFound("There is no provider " + providerId + " to ask"));
    }

    private Chat opened(CustomerId customer, ProviderId provider) {
        Chat enquiry = Chat.enquiry(customer, provider);
        chats.save(enquiry);
        return enquiry;
    }
}
