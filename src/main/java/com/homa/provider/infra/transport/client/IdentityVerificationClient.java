package com.homa.provider.infra.transport.client;

import com.homa.shared.gateway.GatewayHttp;
import com.homa.provider.domain.IdentityCheck;
import com.homa.provider.domain.IdentityNumber;
import com.homa.provider.domain.PhotoRef;
import com.homa.provider.domain.Residency;
import com.homa.provider.usecase.port.out.IdentityVerificationService;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Talks to the identity verification gateway, which fronts the vendor (Kenal or Persona).
 *
 * <pre>
 * POST /verifications/result  {"verificationId": "..."}
 *   -> {"passed": false}   when the person did not pass
 *   -> {"passed": true, "name": "...", "identityNumber": "800101141234", "dateOfBirth": "1980-01-01",
 *       "residency": "CITIZEN|PERMANENT_RESIDENT|FOREIGNER", "facePhotoKey": "...",
 *       "agreedToPrivacyNotice": true, "checkedAt": "2026-12-05T02:00:00Z"}
 * POST /verifications/face-match  {"identityNumber": "...", "photoKey": "..."}  -> {"matches": true}
 * </pre>
 *
 * It only reports facts. Whether they are enough is decided in the domain.
 */
public final class IdentityVerificationClient implements IdentityVerificationService {

    record ResultRequest(String verificationId) {}

    /** Only {@code passed} is always there: a verification that did not pass has no facts. */
    record ResultResponse(
            boolean passed,
            String name,
            String identityNumber,
            String dateOfBirth,
            String residency,
            String facePhotoKey,
            Boolean agreedToPrivacyNotice,
            String checkedAt) {}

    record FaceMatchRequest(String identityNumber, String photoKey) {}

    record FaceMatchResponse(boolean matches) {}

    private final GatewayHttp gateway;

    public IdentityVerificationClient(String baseUrl, String apiKey) {
        this.gateway = new GatewayHttp("identity verification service", baseUrl, apiKey);
    }

    @Override
    public IdentityCheck check(String verificationId) {
        return gateway.post(
                "/verifications/result",
                new ResultRequest(verificationId),
                ResultResponse.class,
                IdentityVerificationClient::toCheck);
    }

    private static IdentityCheck toCheck(ResultResponse result) {
        if (!result.passed()) {
            return IdentityCheck.notPassed();
        }
        return new IdentityCheck(
                true,
                result.name(),
                new IdentityNumber(result.identityNumber()),
                LocalDate.parse(result.dateOfBirth()),
                Residency.valueOf(result.residency()),
                new PhotoRef(result.facePhotoKey()),
                Boolean.TRUE.equals(result.agreedToPrivacyNotice()),
                Instant.parse(result.checkedAt()));
    }

    @Override
    public boolean faceMatches(IdentityNumber number, PhotoRef photo) {
        return gateway.post(
                "/verifications/face-match",
                new FaceMatchRequest(number.digits(), photo.key()),
                FaceMatchResponse.class,
                FaceMatchResponse::matches);
    }
}
