package com.homa.support.usecase.port.in;

import com.homa.support.usecase.dto.SupportSignInRequest;
import com.homa.support.usecase.dto.SupportSignInResponse;

/** Only people Homa adds as Support can sign in to the console (SUP-1). */
public interface SupportSignIn {

    SupportSignInResponse signIn(SupportSignInRequest request);
}
