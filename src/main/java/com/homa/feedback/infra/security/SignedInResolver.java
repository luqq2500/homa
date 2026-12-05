package com.homa.feedback.infra.security;

import com.homa.shared.security.SignInTokenVerifier;
import com.homa.shared.security.VerifiedSignIn;
import com.homa.feedback.infra.transport.controller.SignedInStaff;
import com.homa.feedback.infra.transport.controller.SignedInUser;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * Gives a controller method the caller named in the bearer token: a {@link SignedInUser}, or a
 * {@link SignedInStaff} when the token's verified email is on Homa's staff list.
 */
public final class SignedInResolver implements HandlerMethodArgumentResolver {

    private final SignInTokenVerifier verifier;
    private final Set<String> supportEmails;

    /** {@code supportEmails} are the staff members' emails, in any letter case. */
    public SignedInResolver(SignInTokenVerifier verifier, Set<String> supportEmails) {
        this.verifier = verifier;
        this.supportEmails = supportEmails.stream().map(SignedInResolver::normalised).collect(Collectors.toSet());
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        Class<?> type = parameter.getParameterType();
        return type == SignedInUser.class || type == SignedInStaff.class;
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
            throw new FeedbackAccessDenied("Only Homa staff can do this");
        }
        return new SignedInStaff(normalised(signIn.verifiedEmail()));
    }

    private static String normalised(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
