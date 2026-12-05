package com.homa.provider.infra.transport.controller;

import com.homa.provider.usecase.dto.AddHelperRequest;
import com.homa.provider.usecase.dto.AddHelperResponse;
import com.homa.provider.usecase.dto.DeactivateHelperRequest;
import com.homa.provider.usecase.dto.JoinAsHelperRequest;
import com.homa.provider.usecase.dto.ReactivateHelperRequest;
import com.homa.provider.usecase.dto.RemoveHelperRequest;
import com.homa.provider.usecase.dto.ReplaceProfilePhotoRequest;
import com.homa.provider.usecase.dto.ReplaceProfilePhotoResponse;
import com.homa.provider.usecase.port.in.HelperAdder;
import com.homa.provider.usecase.port.in.HelperDeactivator;
import com.homa.provider.usecase.port.in.HelperReactivator;
import com.homa.provider.usecase.port.in.HelperRemover;
import com.homa.provider.usecase.port.in.ProviderHelperJoiner;
import com.homa.provider.usecase.port.in.ProfilePhotoReplacer;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The provider's team, run by the provider who is signed in: who the helpers are, whether they can be given jobs, their photos. */
@RestController
@RequestMapping("/provider/team")
public class ProviderTeamController {

    public record AddHelperBody(String verificationId) {}

    public record PhotoBody(String photoKey) {}

    private final HelperAdder adder;
    private final ProviderHelperJoiner joiner;
    private final HelperDeactivator deactivator;
    private final HelperReactivator reactivator;
    private final HelperRemover remover;
    private final ProfilePhotoReplacer photos;

    public ProviderTeamController(
            HelperAdder adder,
            ProviderHelperJoiner joiner,
            HelperDeactivator deactivator,
            HelperReactivator reactivator,
            HelperRemover remover,
            ProfilePhotoReplacer photos) {
        this.adder = adder;
        this.joiner = joiner;
        this.deactivator = deactivator;
        this.reactivator = reactivator;
        this.remover = remover;
        this.photos = photos;
    }

    @PostMapping("/helpers")
    @ResponseStatus(HttpStatus.CREATED)
    public AddHelperResponse addHelper(SignedInProvider provider, @RequestBody AddHelperBody body) {
        return adder.add(new AddHelperRequest(provider.signInProvider(), provider.signInSubject(), body.verificationId()));
    }

    @PostMapping("/self")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void providerJoinsAsHelper(SignedInProvider provider) {
        joiner.join(new JoinAsHelperRequest(provider.signInProvider(), provider.signInSubject()));
    }

    @PostMapping("/{personId}/deactivate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivate(SignedInProvider provider, @PathVariable("personId") String personId) {
        deactivator.deactivate(new DeactivateHelperRequest(provider.signInProvider(), provider.signInSubject(), personId));
    }

    @PostMapping("/{personId}/reactivate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reactivate(SignedInProvider provider, @PathVariable("personId") String personId) {
        reactivator.reactivate(new ReactivateHelperRequest(provider.signInProvider(), provider.signInSubject(), personId));
    }

    @PostMapping("/{personId}/remove")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(SignedInProvider provider, @PathVariable("personId") String personId) {
        remover.remove(new RemoveHelperRequest(provider.signInProvider(), provider.signInSubject(), personId));
    }

    @PutMapping("/{personId}/photo")
    public ReplaceProfilePhotoResponse replacePhoto(
            SignedInProvider provider, @PathVariable("personId") String personId, @RequestBody PhotoBody body) {
        return photos.replace(new ReplaceProfilePhotoRequest(
                provider.signInProvider(), provider.signInSubject(), personId, body.photoKey()));
    }
}
