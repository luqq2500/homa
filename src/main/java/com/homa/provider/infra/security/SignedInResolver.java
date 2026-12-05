package com.homa.provider.infra.security;

import com.homa.provider.infra.transport.controller.SignedInOwner;
import com.homa.provider.infra.transport.controller.SignedInSupportAgent;
import com.homa.shared.security.SignInRejected;
import com.homa.shared.security.SignInTokenVerifier;
import com.homa.shared.security.VerifiedSignIn;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * Gives a controller method the caller named in the bearer token: a {@link SignedInOwner}, or a
 * {@link SignedInSupportAgent} when the token's verified email is on Homa's Support list. A method that asks for neither
 * is public.
 */
public final class SignedInResolver implements HandlerMethodArgumentResolver {

    private static final String BEARER = "Bearer ";

    private final SignInTokenVerifier verifier;
    private final Set<String> supportEmails;

    /** {@code supportEmails} are the Support agents' emails, in any letter case. */
    public SignedInResolver(SignInTokenVerifier verifier, Set<String> supportEmails) {
        this.verifier = verifier;
        this.supportEmails = supportEmails.stream().map(SignedInResolver::normalised).collect(Collectors.toSet());
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        Class<?> type = parameter.getParameterType();
        return type == SignedInOwner.class || type == SignedInSupportAgent.class;
    }

    @Override
    public Object resolveArgument(
            MethodParameter parameter,
            ModelAndViewContainer container,
            NativeWebRequest request,
            WebDataBinderFactory binders) {
        VerifiedSignIn signIn = verifier.verify(tokenOf(request.getHeader("Authorization")));
        if (parameter.getParameterType() == SignedInOwner.class) {
            return new SignedInOwner(signIn.provider(), signIn.subject());
        }
        if (signIn.verifiedEmail() == null || !supportEmails.contains(normalised(signIn.verifiedEmail()))) {
            throw new SupportAccessDenied("Only Homa Support can do this");
        }
        return new SignedInSupportAgent(normalised(signIn.verifiedEmail()));
    }

    private static String tokenOf(String authorization) {
        if (authorization == null || !authorization.regionMatches(true, 0, BEARER, 0, BEARER.length())) {
            throw new SignInRejected("Sign in with Google or Apple to continue");
        }
        return authorization.substring(BEARER.length()).trim();
    }

    private static String normalised(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
