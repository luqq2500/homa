package com.homa.provider.usecase;

import com.homa.provider.domain.Person;
import com.homa.provider.domain.PersonId;
import com.homa.provider.domain.PhotoRef;
import com.homa.provider.domain.Provider;
import com.homa.provider.usecase.dto.ReplaceProfilePhotoRequest;
import com.homa.provider.usecase.dto.ReplaceProfilePhotoResponse;
import com.homa.provider.usecase.exception.PersonNotFound;
import com.homa.provider.usecase.exception.PhotoNotUploaded;
import com.homa.provider.usecase.port.in.ProfilePhotoReplacer;
import com.homa.provider.usecase.port.out.IdentityVerificationService;
import com.homa.provider.usecase.port.out.MediaStore;
import com.homa.provider.usecase.port.out.PersonRepository;

/** A new face photo replaces the old one only once the verification service confirms it is the same face (SETUP-4). The photo that is not kept is deleted. */
public final class PersonReplaceProfilePhoto implements ProfilePhotoReplacer {

    private final SignedInProviders signedIn;
    private final PersonRepository persons;
    private final IdentityVerificationService verification;
    private final MediaStore media;

    public PersonReplaceProfilePhoto(
            SignedInProviders signedIn,
            PersonRepository persons,
            IdentityVerificationService verification,
            MediaStore media) {
        this.signedIn = signedIn;
        this.persons = persons;
        this.verification = verification;
        this.media = media;
    }

    @Override
    public ReplaceProfilePhotoResponse replace(ReplaceProfilePhotoRequest request) {
        Provider provider = signedIn.providerOf(request.signInProvider(), request.signInSubject());
        PersonId personId = new PersonId(request.personId());
        if (!provider.includes(personId)) {
            throw new PersonNotFound("That person is not on this provider's team");
        }
        Person person = persons.findById(personId).orElseThrow(() -> new PersonNotFound("That person is not known"));
        PhotoRef photo = new PhotoRef(request.photoKey());
        if (!media.holds(personId.value(), photo.key())) {
            throw new PhotoNotUploaded("Upload the new photo for this person before replacing the old one");
        }
        PhotoRef replaced = person.photo();

        person.proposePhoto(photo);
        boolean verified = verification.faceMatches(person.identityNumber(), photo);
        if (verified) {
            person.approvePendingPhoto();
            media.delete(replaced.key());
        } else {
            person.rejectPendingPhoto();
            media.delete(photo.key());
        }
        persons.save(person);
        return new ReplaceProfilePhotoResponse(verified);
    }
}
