package com.homa.chat.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.chat.usecase.dto.PostMessageRequest;
import com.homa.chat.usecase.dto.RequestChatPhotoUploadRequest;
import com.homa.chat.usecase.dto.RequestChatPhotoUploadResponse;
import com.homa.chat.usecase.dto.StartEnquiryRequest;
import com.homa.chat.usecase.exception.ChatNotFound;
import com.homa.chat.usecase.exception.PhotoNotUploaded;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** A photo goes straight to storage, so a party first asks where to put it, and only a photo that arrived can be sent. */
class PartyChatPhotoTest {

    private static final String PHOTO_NEEDED = "Upload the photo for this chat before sending it in a message";

    private final ChatWorld world = new ChatWorld();

    @BeforeEach
    void theCustomersSaturdayJobIsRequested() {
        world.theCustomersSaturdayJobIsRequested();
    }

    private RequestChatPhotoUploadRequest request(String account, String chatId, String type) {
        return new RequestChatPhotoUploadRequest(account, chatId, type, 200_000);
    }

    @Test
    @Tag("CHAT-2")
    void theCustomerAndTheProviderOfAChatAreGivenAPlaceToUploadAPhoto() {
        RequestChatPhotoUploadResponse forCustomer =
                world.photoUpload.requestUpload(request(ChatWorld.AISYAH, ChatWorld.RESERVATION, "image/jpeg"));
        RequestChatPhotoUploadResponse forProvider =
                world.photoUpload.requestUpload(request(ChatWorld.AZMAN, ChatWorld.RESERVATION, "image/png"));

        assertThat(forCustomer.key()).startsWith("chat/" + ChatWorld.RESERVATION + "/");
        assertThat(forCustomer.uploadUrl()).endsWith(forCustomer.key());
        assertThat(forCustomer.contentType()).isEqualTo("image/jpeg");
        assertThat(forCustomer.expiresAt()).isEqualTo(InMemoryMediaStore.SLOT_EXPIRES);
        assertThat(forProvider.contentType()).isEqualTo("image/png");
        assertThat(forProvider.key()).isNotEqualTo(forCustomer.key());
    }

    @Test
    @Tag("CHAT-2")
    void someoneElseOrAChatThatDoesNotExistIsGivenNoPlaceToUpload() {
        assertThatThrownBy(() -> world.photoUpload.requestUpload(
                        request(ChatWorld.MEI, ChatWorld.RESERVATION, "image/jpeg")))
                .isInstanceOf(ChatNotFound.class);
        assertThatThrownBy(() -> world.photoUpload.requestUpload(
                        request(ChatWorld.AISYAH, "no-such-chat", "image/jpeg")))
                .isInstanceOf(ChatNotFound.class);
    }

    @Test
    @Tag("CHAT-2")
    void aFileThatIsNotAPhotoIsRefused() {
        assertThatThrownBy(() -> world.photoUpload.requestUpload(
                        request(ChatWorld.AISYAH, ChatWorld.RESERVATION, "application/pdf")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("A photo is a JPEG, PNG, WebP or HEIC image");
    }

    @Test
    @Tag("CHAT-2")
    void aMessageCannotQuoteAPhotoThatWasNeverUploaded() {
        String slotOnly = world.photoUpload
                .requestUpload(request(ChatWorld.AISYAH, ChatWorld.RESERVATION, "image/jpeg"))
                .key();

        assertThatThrownBy(() -> world.post.post(
                        new PostMessageRequest(ChatWorld.AISYAH, ChatWorld.RESERVATION, "Look", slotOnly)))
                .isInstanceOf(PhotoNotUploaded.class)
                .hasMessage(PHOTO_NEEDED);
        assertThatThrownBy(() -> world.post.post(new PostMessageRequest(
                        ChatWorld.AISYAH, ChatWorld.RESERVATION, "Look", "chat/" + ChatWorld.RESERVATION + "/made-up")))
                .isInstanceOf(PhotoNotUploaded.class);
        assertThat(world.chats.find(new com.homa.chat.domain.ChatId(ChatWorld.RESERVATION)).orElseThrow().messages())
                .isEmpty();
    }

    @Test
    @Tag("CHAT-2")
    void aMessageCannotQuoteAPhotoUploadedForAnotherChat() {
        String enquiry = world.startEnquiry
                .start(new StartEnquiryRequest(ChatWorld.AISYAH, ChatWorld.KEMAS_HOME))
                .chatId();
        String photoOfTheEnquiry = world.uploadsAPhoto(ChatWorld.AISYAH, enquiry);

        assertThatThrownBy(() -> world.post.post(
                        new PostMessageRequest(ChatWorld.AISYAH, ChatWorld.RESERVATION, "Look", photoOfTheEnquiry)))
                .isInstanceOf(PhotoNotUploaded.class);
    }

    @Test
    @Tag("CHAT-2")
    void aMessageWithoutAPhotoNeedsNoUpload() {
        var sent = world.post.post(new PostMessageRequest(ChatWorld.AISYAH, ChatWorld.RESERVATION, "Hello", null));

        assertThat(sent.photo()).isNull();
    }
}
