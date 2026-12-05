package com.homa.homeowner.infra.security;

import com.homa.homeowner.infra.transport.controller.SignedInHomeowner;
import com.homa.shared.security.SignInTokenVerifier;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/** Gives a controller method the account that signed in with Google or Apple, as the bearer token proved. */
public final class SignedInHomeownerResolver implements HandlerMethodArgumentResolver {

    private final SignInTokenVerifier verifier;

    public SignedInHomeownerResolver(SignInTokenVerifier verifier) {
        this.verifier = verifier;
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.getParameterType() == SignedInHomeowner.class;
    }

    @Override
    public Object resolveArgument(
            MethodParameter parameter,
            ModelAndViewContainer container,
            NativeWebRequest request,
            WebDataBinderFactory binders) {
        return new SignedInHomeowner(verifier.verifyBearer(request.getHeader("Authorization")).accountKey());
    }
}
