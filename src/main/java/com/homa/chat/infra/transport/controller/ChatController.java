package com.homa.chat.infra.transport.controller;

import com.homa.chat.usecase.dto.ListChatsRequest;
import com.homa.chat.usecase.dto.ListChatsResponse;
import com.homa.chat.usecase.dto.PostMessageRequest;
import com.homa.chat.usecase.dto.PostMessageResponse;
import com.homa.chat.usecase.dto.RequestChatPhotoUploadRequest;
import com.homa.chat.usecase.dto.RequestChatPhotoUploadResponse;
import com.homa.chat.usecase.dto.StartEnquiryRequest;
import com.homa.chat.usecase.dto.StartEnquiryResponse;
import com.homa.chat.usecase.dto.ViewChatRequest;
import com.homa.chat.usecase.dto.ViewChatResponse;
import com.homa.chat.usecase.port.in.ChatLister;
import com.homa.chat.usecase.port.in.ChatPhotoUploader;
import com.homa.chat.usecase.port.in.ChatViewer;
import com.homa.chat.usecase.port.in.EnquiryStarter;
import com.homa.chat.usecase.port.in.MessagePoster;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** What a signed-in user does with chats: a customer starts an Enquiry, and a customer or provider lists, reads and writes. */
@RestController
@RequestMapping("/chats")
public class ChatController {

    public record EnquiryBody(String providerId) {}

    public record MessageBody(String text, String photo) {}

    public record PhotoUploadBody(String contentType, long sizeBytes) {}

    private final EnquiryStarter enquiryStarter;
    private final MessagePoster poster;
    private final ChatViewer viewer;
    private final ChatLister lister;
    private final ChatPhotoUploader uploader;

    public ChatController(
            EnquiryStarter enquiryStarter,
            MessagePoster poster,
            ChatViewer viewer,
            ChatLister lister,
            ChatPhotoUploader uploader) {
        this.enquiryStarter = enquiryStarter;
        this.poster = poster;
        this.viewer = viewer;
        this.lister = lister;
        this.uploader = uploader;
    }

    @PostMapping("/enquiries")
    @ResponseStatus(HttpStatus.CREATED)
    public StartEnquiryResponse startEnquiry(SignedInUser user, @RequestBody EnquiryBody body) {
        return enquiryStarter.start(new StartEnquiryRequest(user.account(), body.providerId()));
    }

    @GetMapping
    public ListChatsResponse list(SignedInUser user) {
        return lister.list(new ListChatsRequest(user.account()));
    }

    @GetMapping("/{chatId}")
    public ViewChatResponse view(SignedInUser user, @PathVariable("chatId") String chatId) {
        return viewer.view(new ViewChatRequest(user.account(), chatId));
    }

    @PostMapping("/{chatId}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public PostMessageResponse post(
            SignedInUser user, @PathVariable("chatId") String chatId, @RequestBody MessageBody body) {
        return poster.post(new PostMessageRequest(user.account(), chatId, body.text(), body.photo()));
    }

    @PostMapping("/{chatId}/photos")
    @ResponseStatus(HttpStatus.CREATED)
    public RequestChatPhotoUploadResponse requestPhotoUpload(
            SignedInUser user, @PathVariable("chatId") String chatId, @RequestBody PhotoUploadBody body) {
        return uploader.requestUpload(
                new RequestChatPhotoUploadRequest(user.account(), chatId, body.contentType(), body.sizeBytes()));
    }
}
