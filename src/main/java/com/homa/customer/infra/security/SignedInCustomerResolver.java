package com.homa.customer.infra.security;

import com.homa.customer.infra.transport.controller.SignedInCustomer;
import com.homa.shared.security.SignInTokenVerifier;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/** Gives a controller method the account that signed in with Google or Apple, as the bearer token proved. */
public final class SignedInCustomerResolver implements HandlerMethodArgumentResolver {

    private final SignInTokenVerifier verifier;

    public SignedInCustomerResolver(SignInTokenVerifier verifier) {
        this.verifier = verifier;
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.getParameterType() == SignedInCustomer.class;
    }

    @Override
    public Object resolveArgument(
            MethodParameter parameter,
            ModelAndViewContainer container,
            NativeWebRequest request,
            WebDataBinderFactory binders) {
        return new SignedInCustomer(verifier.verifyBearer(request.getHeader("Authorization")).accountKey());
    }
}
