package com.homa.reservation.infra.security;

import com.homa.reservation.infra.transport.controller.SignedInUser;
import com.homa.shared.security.SignInTokenVerifier;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/** Gives a controller method the account that signed in with Google or Apple, as the bearer token proved. */
public final class SignedInUserResolver implements HandlerMethodArgumentResolver {

    private final SignInTokenVerifier verifier;

    public SignedInUserResolver(SignInTokenVerifier verifier) {
        this.verifier = verifier;
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.getParameterType() == SignedInUser.class;
    }

    @Override
    public Object resolveArgument(
            MethodParameter parameter,
            ModelAndViewContainer container,
            NativeWebRequest request,
            WebDataBinderFactory binders) {
        return new SignedInUser(verifier.verifyBearer(request.getHeader("Authorization")).accountKey());
    }
}
