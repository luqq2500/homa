package com.homa.chat.usecase.ie;

import com.homa.chat.domain.Chat;
import com.homa.chat.domain.CustomerId;
import com.homa.chat.usecase.port.in.CustomerDataErasedIEHandler;
import com.homa.chat.usecase.port.out.ChatRepository;
import com.homa.chat.usecase.port.out.CustomerDirectory;
import com.homa.chat.usecase.port.out.MediaStore;
import com.homa.ie.events.CustomerDataErasedIE;
import java.time.Clock;
import java.util.List;

/**
 * A customer's account was deleted: what was said in their Enquiries and in the chats of their finished reservations is
 * cleared, and the account they signed in with is forgotten. A chat that still takes messages keeps them (Compliance).
 */
public final class HandleCustomerDataErasedIE implements CustomerDataErasedIEHandler {

    private final ChatRepository chats;
    private final CustomerDirectory customers;
    private final MediaStore media;
    private final Clock clock;

    public HandleCustomerDataErasedIE(
            ChatRepository chats, CustomerDirectory customers, MediaStore media, Clock clock) {
        this.chats = chats;
        this.customers = customers;
        this.media = media;
        this.clock = clock;
    }

    @Override
    public void handle(CustomerDataErasedIE event) {
        CustomerId customer = new CustomerId(event.customerId());
        for (Chat chat : chats.findOfCustomer(customer)) {
            List<String> photos = chat.photos();
            if (chat.anonymiseForDeletedCustomer(clock.instant())) {
                photos.forEach(media::delete);
            }
            chats.save(chat);
        }
        customers.forget(customer);
    }
}
