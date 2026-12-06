package com.homa.customer.infra.transport.controller;

import com.homa.customer.usecase.dto.RegisterCustomerRequest;
import com.homa.customer.usecase.dto.RegisterCustomerResponse;
import com.homa.customer.usecase.dto.RequestProfilePhotoUploadRequest;
import com.homa.customer.usecase.dto.RequestProfilePhotoUploadResponse;
import com.homa.customer.usecase.port.in.CustomerRegistrar;
import com.homa.customer.usecase.port.in.ProfilePhotoUploader;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** A person who signed in with Google or Apple registers as a customer. */
@RestController
@RequestMapping("/customer")
public class CustomerController {

    public record RegisterBody(
            String name, String address, String city, String arrivalNote, String photoKey, String agreedTermsVersion) {}

    public record PhotoUploadBody(String contentType, long sizeBytes) {}

    private final CustomerRegistrar registrar;
    private final ProfilePhotoUploader uploader;

    public CustomerController(CustomerRegistrar registrar, ProfilePhotoUploader uploader) {
        this.registrar = registrar;
        this.uploader = uploader;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RegisterCustomerResponse register(SignedInCustomer signedIn, @RequestBody RegisterBody body) {
        return registrar.register(new RegisterCustomerRequest(
                signedIn.account(),
                body.name(),
                body.address(),
                body.city(),
                body.arrivalNote(),
                body.photoKey(),
                body.agreedTermsVersion()));
    }

    @PostMapping("/photo")
    @ResponseStatus(HttpStatus.CREATED)
    public RequestProfilePhotoUploadResponse requestPhotoUpload(
            SignedInCustomer signedIn, @RequestBody PhotoUploadBody body) {
        return uploader.requestUpload(
                new RequestProfilePhotoUploadRequest(signedIn.account(), body.contentType(), body.sizeBytes()));
    }
}
