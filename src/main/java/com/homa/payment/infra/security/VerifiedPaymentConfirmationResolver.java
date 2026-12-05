package com.homa.payment.infra.security;

import com.homa.payment.infra.transport.controller.VerifiedPaymentConfirmation;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * Accepts a payment confirmation only from the payment provider. The gateway signs the exact body it sends with the
 * secret it shares with Homa, and puts the HMAC-SHA256 in hex in the {@code X-Homa-Signature} header as
 * {@code sha256=<hex>}. Without a secret set, nothing is accepted.
 */
public final class VerifiedPaymentConfirmationResolver implements HandlerMethodArgumentResolver {

    static final String HEADER = "X-Homa-Signature";
    private static final String PREFIX = "sha256=";

    private final byte[] secret;

    public VerifiedPaymentConfirmationResolver(String secret) {
        this.secret = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.getParameterType() == VerifiedPaymentConfirmation.class;
    }

    @Override
    public Object resolveArgument(
            MethodParameter parameter,
            ModelAndViewContainer container,
            NativeWebRequest request,
            WebDataBinderFactory binders) {
        HttpServletRequest http = request.getNativeRequest(HttpServletRequest.class);
        String body = readBody(http);
        String signature = request.getHeader(HEADER);
        if (secret.length == 0 || signature == null || !signature.startsWith(PREFIX) || !matches(body, signature)) {
            throw new ConfirmationNotSigned("The payment confirmation is not signed by the payment provider");
        }
        return new VerifiedPaymentConfirmation(body);
    }

    private boolean matches(String body, String signature) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            byte[] expected = mac.doFinal(body.getBytes(StandardCharsets.UTF_8));
            byte[] given = HexFormat.of().parseHex(signature.substring(PREFIX.length()));
            return MessageDigest.isEqual(expected, given);
        } catch (IllegalArgumentException notHex) {
            return false;
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 is not available", e);
        }
    }

    private static String readBody(HttpServletRequest request) {
        try {
            return new String(request.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("The payment confirmation could not be read", e);
        }
    }
}
