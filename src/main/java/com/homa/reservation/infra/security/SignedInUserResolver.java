package com.homa.reservation.infra.security;

import com.homa.reservation.infra.transport.controller.SignedInSupportAgent;
import com.homa.reservation.infra.transport.controller.SignedInUser;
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
 * Gives a controller method the caller named in the bearer token: the account that signed in with Google or Apple as a
 * {@link SignedInUser}, or a {@link SignedInSupportAgent} when the token's verified email is on Homa's Support list.
 */
public final class SignedInUserResolver implements HandlerMethodArgumentResolver {

    private final SignInTokenVerifier verifier;
    private final Set<String> supportEmails;

    /** {@code supportEmails} are the Support agents' emails, in any letter case. */
    public SignedInUserResolver(SignInTokenVerifier verifier, Set<String> supportEmails) {
        this.verifier = verifier;
        this.supportEmails = supportEmails.stream().map(SignedInUserResolver::normalised).collect(Collectors.toSet());
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        Class<?> type = parameter.getParameterType();
        return type == SignedInUser.class || type == SignedInSupportAgent.class;
    }

    @Override
    public Object resolveArgument(
            MethodParameter parameter,
            ModelAndViewContainer container,
            NativeWebRequest request,
            WebDataBinderFactory binders) {
        VerifiedSignIn signIn = verifier.verifyBearer(request.getHeader("Authorization"));
        if (parameter.getParameterType() == SignedInUser.class) {
            return new SignedInUser(signIn.accountKey());
        }
        if (signIn.verifiedEmail() == null || !supportEmails.contains(normalised(signIn.verifiedEmail()))) {
            throw new SupportAccessDenied("Only Homa Support can do this");
        }
        return new SignedInSupportAgent(normalised(signIn.verifiedEmail()));
    }

    private static String normalised(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
