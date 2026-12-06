package com.homa.support.usecase;

import com.homa.support.usecase.dto.SupportSignInRequest;
import com.homa.support.usecase.dto.SupportSignInResponse;
import com.homa.support.usecase.exception.NotAllowListed;
import com.homa.support.usecase.port.in.SupportSignIn;
import com.homa.support.usecase.port.out.SupportUsers;

public final class SignInSupport implements SupportSignIn {

    private final SupportUsers users;

    public SignInSupport(SupportUsers users) {
        this.users = users;
    }

    @Override
    public SupportSignInResponse signIn(SupportSignInRequest request) {
        if (!users.isAllowListed(request.email())) {
            throw new NotAllowListed(request.email() + " is not Support");
        }
        return new SupportSignInResponse(request.email());
    }
}
