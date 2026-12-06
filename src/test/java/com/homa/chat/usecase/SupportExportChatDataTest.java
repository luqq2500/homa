package com.homa.chat.usecase;

import static com.homa.testsupport.Exported.list;
import static org.assertj.core.api.Assertions.assertThat;

import com.homa.chat.usecase.dto.ExportPersonalDataRequest;
import com.homa.chat.usecase.dto.PostMessageRequest;
import com.homa.chat.usecase.dto.StartEnquiryRequest;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** What Chat tells Support staff when a customer asks for their personal data: every chat of theirs with every message. */
class SupportExportChatDataTest {

    private final ChatWorld world = new ChatWorld();
    private final SupportExportChatData export = new SupportExportChatData(world.chats, world.media);

    @Test
    void aReservationChatIsExportedWithItsMessages() {
        world.theCustomersSaturdayJobIsRequested();
        String photo = world.uploadsAPhoto(ChatWorld.AISYAH, ChatWorld.RESERVATION);
        world.post.post(new PostMessageRequest(ChatWorld.AISYAH, ChatWorld.RESERVATION, "The gate code is 1234", photo));

        Map<String, Object> data = export.export(new ExportPersonalDataRequest("aisyah-1")).data();

        assertThat(data).containsOnlyKeys("chats");
        assertThat(list(data.get("chats"))).hasSize(1);
        Map<String, Object> chat = list(data.get("chats")).get(0);
        assertThat(chat)
                .containsEntry("chatId", ChatWorld.RESERVATION)
                .containsEntry("kind", "RESERVATION")
                .containsEntry("providerId", ChatWorld.KEMAS_HOME)
                .containsEntry("reservationId", ChatWorld.RESERVATION);
        assertThat(list(chat.get("messages"))).hasSize(1);
        assertThat(list(chat.get("messages")).get(0))
                .containsEntry("author", "CUSTOMER")
                .containsEntry("text", "The gate code is 1234")
                .containsEntry("photo", "https://files.example/view/" + photo)
                .containsEntry("sentAt", world.clock.instant().toString());
    }

    @Test
    void anEnquiryHasNoReservationAndAMessageWithoutAPhotoHasNone() {
        String enquiry =
                world.startEnquiry.start(new StartEnquiryRequest(ChatWorld.AISYAH, ChatWorld.KEMAS_HOME)).chatId();
        world.post.post(new PostMessageRequest(ChatWorld.AISYAH, enquiry, "Do you bring a ladder?", null));

        Map<String, Object> data = export.export(new ExportPersonalDataRequest("aisyah-1")).data();

        Map<String, Object> chat = list(data.get("chats")).get(0);
        assertThat(chat).containsEntry("kind", "ENQUIRY").containsEntry("reservationId", null);
        assertThat(list(chat.get("messages")).get(0)).containsEntry("photo", null);
    }

    @Test
    void anotherCustomersChatsAreNotIncluded() {
        world.theCustomersSaturdayJobIsRequested();

        Map<String, Object> data = export.export(new ExportPersonalDataRequest("mei-1")).data();

        assertThat(list(data.get("chats"))).isEmpty();
    }
}
