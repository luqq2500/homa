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
import com.homa.provider.usecase.port.in.OwnerHelperJoiner;
import com.homa.provider.usecase.port.in.ProfilePhotoReplacer;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The provider's team, run by its signed-in owner: who the helpers are, whether they can be given jobs, their photos. */
@RestController
@RequestMapping("/provider/team")
public class OwnerTeamController {

    public record AddHelperBody(String verificationId) {}

    public record PhotoBody(String photoKey) {}

    private final HelperAdder adder;
    private final OwnerHelperJoiner joiner;
    private final HelperDeactivator deactivator;
    private final HelperReactivator reactivator;
    private final HelperRemover remover;
    private final ProfilePhotoReplacer photos;

    public OwnerTeamController(
            HelperAdder adder,
            OwnerHelperJoiner joiner,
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
    public AddHelperResponse addHelper(SignedInOwner owner, @RequestBody AddHelperBody body) {
        return adder.add(new AddHelperRequest(owner.signInProvider(), owner.signInSubject(), body.verificationId()));
    }

    @PostMapping("/owner")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void ownerJoinsAsHelper(SignedInOwner owner) {
        joiner.join(new JoinAsHelperRequest(owner.signInProvider(), owner.signInSubject()));
    }

    @PostMapping("/{personId}/deactivate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivate(SignedInOwner owner, @PathVariable("personId") String personId) {
        deactivator.deactivate(new DeactivateHelperRequest(owner.signInProvider(), owner.signInSubject(), personId));
    }

    @PostMapping("/{personId}/reactivate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reactivate(SignedInOwner owner, @PathVariable("personId") String personId) {
        reactivator.reactivate(new ReactivateHelperRequest(owner.signInProvider(), owner.signInSubject(), personId));
    }

    @PostMapping("/{personId}/remove")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(SignedInOwner owner, @PathVariable("personId") String personId) {
        remover.remove(new RemoveHelperRequest(owner.signInProvider(), owner.signInSubject(), personId));
    }

    @PutMapping("/{personId}/photo")
    public ReplaceProfilePhotoResponse replacePhoto(
            SignedInOwner owner, @PathVariable("personId") String personId, @RequestBody PhotoBody body) {
        return photos.replace(new ReplaceProfilePhotoRequest(
                owner.signInProvider(), owner.signInSubject(), personId, body.photoKey()));
    }
}
