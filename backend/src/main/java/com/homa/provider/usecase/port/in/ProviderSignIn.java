package com.homa.provider.usecase.port.in;

import com.homa.provider.usecase.dto.ProviderSignInRequest;
import com.homa.provider.usecase.dto.ProviderSignInResponse;

/** A Google or Apple account signs in as a provider, if it holds one (PRV-2). */
public interface ProviderSignIn {

    ProviderSignInResponse signIn(ProviderSignInRequest request);
}
