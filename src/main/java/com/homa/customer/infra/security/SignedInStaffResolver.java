package com.homa.customer.infra.security;

import com.homa.customer.infra.transport.controller.SignedInStaff;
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

/** Gives a controller method the Homa staff member named in the bearer token, when its verified email is on the staff list. */
public final class SignedInStaffResolver implements HandlerMethodArgumentResolver {

    private final SignInTokenVerifier verifier;
    private final Set<String> supportEmails;

    /** {@code supportEmails} are the staff members' emails, in any letter case. */
    public SignedInStaffResolver(SignInTokenVerifier verifier, Set<String> supportEmails) {
        this.verifier = verifier;
        this.supportEmails = supportEmails.stream().map(SignedInStaffResolver::normalised).collect(Collectors.toSet());
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.getParameterType() == SignedInStaff.class;
    }

    @Override
    public Object resolveArgument(
            MethodParameter parameter,
            ModelAndViewContainer container,
            NativeWebRequest request,
            WebDataBinderFactory binders) {
        VerifiedSignIn signIn = verifier.verifyBearer(request.getHeader("Authorization"));
        if (signIn.verifiedEmail() == null || !supportEmails.contains(normalised(signIn.verifiedEmail()))) {
            throw new CustomerAccessDenied("Only Homa staff can do this");
        }
        return new SignedInStaff(normalised(signIn.verifiedEmail()));
    }

    private static String normalised(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
