package com.homa.chat.usecase.port.out;

import com.homa.chat.domain.Chat;
import com.homa.chat.domain.ChatId;
import com.homa.chat.domain.CustomerId;
import com.homa.chat.domain.ProviderId;
import java.util.List;
import java.util.Optional;

/** Where chats are kept. A save made on top of a chat that has changed since fails, and the first change wins. */
public interface ChatRepository {

    Optional<Chat> find(ChatId id);

    /** The Enquiry a customer has with a provider, if there is one. There is never more than one. */
    Optional<Chat> findEnquiry(CustomerId customer, ProviderId provider);

    List<Chat> findOfCustomer(CustomerId customer);

    List<Chat> findOfProvider(ProviderId provider);

    void save(Chat chat);
}
