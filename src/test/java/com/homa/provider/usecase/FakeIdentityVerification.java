package com.homa.provider.usecase;

import com.homa.provider.domain.IdentityCheck;
import com.homa.provider.domain.IdentityNumber;
import com.homa.provider.domain.PhotoRef;
import com.homa.provider.usecase.port.out.IdentityVerificationService;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The verification service, with the checks the test says people finished. */
final class FakeIdentityVerification implements IdentityVerificationService {

    private final Map<String, IdentityCheck> finished = new HashMap<>();
    private final List<PhotoRef> photosChecked = new ArrayList<>();
    private boolean faceMatches = true;

    void finished(String verificationId, IdentityCheck check) {
        finished.put(verificationId, check);
    }

    void faceWillNotMatch() {
        faceMatches = false;
    }

    List<PhotoRef> photosChecked() {
        return photosChecked;
    }

    @Override
    public IdentityCheck check(String verificationId) {
        IdentityCheck check = finished.get(verificationId);
        if (check == null) {
            throw new IllegalStateException("No finished verification " + verificationId);
        }
        return check;
    }

    @Override
    public boolean faceMatches(IdentityNumber number, PhotoRef photo) {
        photosChecked.add(photo);
        return faceMatches;
    }
}
