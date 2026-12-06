package com.homa.provider.usecase;

import com.homa.provider.domain.Person;
import com.homa.provider.domain.Provider;
import com.homa.provider.domain.Team;
import com.homa.provider.usecase.dto.FacePhotoRequest;
import com.homa.provider.usecase.dto.FacePhotoResponse;
import com.homa.provider.usecase.exception.ProviderNotFound;
import com.homa.provider.usecase.port.in.FacePhotoReplacer;
import com.homa.provider.usecase.port.out.IdentityVerificationService;
import com.homa.provider.usecase.port.out.ProviderRepository;
import com.homa.provider.usecase.port.out.TeamRepository;

public final class ReplaceFacePhoto implements FacePhotoReplacer {

    private final ProviderRepository providers;
    private final TeamRepository teams;
    private final IdentityVerificationService identityService;

    public ReplaceFacePhoto(ProviderRepository providers, TeamRepository teams, IdentityVerificationService identityService) {
        this.providers = providers;
        this.teams = teams;
        this.identityService = identityService;
    }

    @Override
    public FacePhotoResponse replace(FacePhotoRequest request) {
        Provider provider = Providers.load(providers, request.providerId());
        if (provider.owner().id().equals(request.personId())) {
            Person owner = check(provider.owner(), request.photoReference());
            providers.save(provider.withOwner(owner));
            return new FacePhotoResponse(owner.photoId().equals(request.photoReference()));
        }
        Team team = teams.of(provider.id());
        Person helper = team.members().stream()
                .map(Team.Member::person)
                .filter(p -> p.id().equals(request.personId()))
                .findFirst()
                .orElseThrow(() -> new ProviderNotFound("Provider " + provider.id() + " has no person " + request.personId()));
        Person checked = check(helper, request.photoReference());
        teams.save(provider.id(), team.update(checked));
        return new FacePhotoResponse(checked.photoId().equals(request.photoReference()));
    }

    /** The new photo is pending; it replaces the current one only if the verification service confirms it. */
    private Person check(Person person, String photoReference) {
        Person pending = person.withPendingPhoto(photoReference);
        return identityService.facePhotoMatches(photoReference, person.identityNumber()) ? pending.photoVerified(photoReference) : pending;
    }
}
