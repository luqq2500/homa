package com.homa.app;

import com.homa.shared.security.SignInTokenVerifier;
import com.homa.provider.infra.security.SignedInResolver;
import com.homa.provider.infra.transport.ProviderExceptionHandler;
import com.homa.provider.infra.transport.controller.CustomerProviderController;
import com.homa.provider.infra.transport.controller.ProviderController;
import com.homa.provider.infra.transport.controller.ProviderTeamController;
import com.homa.provider.infra.transport.controller.SupportIdentityController;
import com.homa.provider.usecase.port.in.CalendarConnector;
import com.homa.provider.usecase.port.in.HelperAdder;
import com.homa.provider.usecase.port.in.HelperDeactivator;
import com.homa.provider.usecase.port.in.HelperReactivator;
import com.homa.provider.usecase.port.in.HelperRemover;
import com.homa.provider.usecase.port.in.IdentityNumberRevealer;
import com.homa.provider.usecase.port.in.OfferingEditor;
import com.homa.provider.usecase.port.in.ProviderCloser;
import com.homa.provider.usecase.port.in.ProviderHelperJoiner;
import com.homa.provider.usecase.port.in.PayoutAccountChanger;
import com.homa.provider.usecase.port.in.ProfilePhotoReplacer;
import com.homa.provider.usecase.port.in.ProfilePhotoUploader;
import com.homa.provider.usecase.port.in.ProviderFinder;
import com.homa.provider.usecase.port.in.ProviderOnboarder;
import com.homa.provider.usecase.port.in.ProviderPageViewer;
import com.homa.provider.usecase.port.in.WorkingHoursSetter;
import java.util.HashSet;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Wires the Provider context's REST API: who counts as Support, and the controllers.
 */
@Configuration
class ProviderWebConfiguration implements WebMvcConfigurer {

    private final SignedInResolver signedIn;

    ProviderWebConfiguration(SignedInResolver signedIn) {
        this.signedIn = signedIn;
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(signedIn);
    }

    @Bean
    static SignedInResolver signedInResolver(
            SignInTokenVerifier verifier, @Value("${homa.provider.support-agents:}") List<String> supportAgentEmails) {
        return new SignedInResolver(verifier, new HashSet<>(supportAgentEmails));
    }

    @Bean
    ProviderExceptionHandler providerExceptionHandler() {
        return new ProviderExceptionHandler();
    }

    @Bean
    ProviderController providerController(
            ProviderOnboarder onboarder,
            OfferingEditor offerings,
            WorkingHoursSetter workingHours,
            CalendarConnector calendars,
            PayoutAccountChanger payoutAccounts,
            ProviderCloser closer) {
        return new ProviderController(onboarder, offerings, workingHours, calendars, payoutAccounts, closer);
    }

    @Bean
    ProviderTeamController providerTeamController(
            HelperAdder adder,
            ProviderHelperJoiner joiner,
            HelperDeactivator deactivator,
            HelperReactivator reactivator,
            HelperRemover remover,
            ProfilePhotoReplacer photos,
            ProfilePhotoUploader uploader) {
        return new ProviderTeamController(adder, joiner, deactivator, reactivator, remover, photos, uploader);
    }

    @Bean
    CustomerProviderController customerProviderController(ProviderFinder finder, ProviderPageViewer pages) {
        return new CustomerProviderController(finder, pages);
    }

    @Bean
    SupportIdentityController supportIdentityController(IdentityNumberRevealer revealer) {
        return new SupportIdentityController(revealer);
    }
}
