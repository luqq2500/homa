package com.homa.app;

import com.homa.customer.infra.event.OutboxCustomerIEPublisher;
import com.homa.customer.infra.persistent.JdbcCustomers;
import com.homa.customer.infra.persistent.ClasspathPrivacyNotices;
import com.homa.customer.infra.security.SignedInCustomerResolver;
import com.homa.customer.infra.security.SignedInStaffResolver;
import com.homa.customer.infra.transport.controller.CustomerSupportController;
import com.homa.customer.infra.transport.controller.PrivacyNoticeController;
import com.homa.customer.infra.persistent.S3MediaStore;
import com.homa.customer.usecase.CustomerRequestProfilePhotoUpload;
import com.homa.customer.usecase.SupportDeleteCustomerAccount;
import com.homa.customer.usecase.port.in.ProfilePhotoUploader;
import com.homa.customer.usecase.port.out.MediaStore;
import com.homa.shared.media.S3Files;
import com.homa.customer.usecase.SupportExportCustomerData;
import com.homa.customer.usecase.VisitorReadPrivacyNotice;
import com.homa.customer.usecase.port.in.CustomerAccountDeleter;
import com.homa.customer.usecase.port.in.PersonalDataExporter;
import com.homa.customer.usecase.port.in.PrivacyNoticeReader;
import com.homa.customer.usecase.port.out.PrivacyNotices;
import com.homa.customer.infra.transport.CustomerExceptionHandler;
import com.homa.customer.infra.transport.controller.CustomerController;
import com.homa.customer.usecase.CustomerRegister;
import com.homa.customer.usecase.port.in.CustomerRegistrar;
import com.homa.customer.usecase.port.out.CustomerIEPublisher;
import com.homa.customer.usecase.port.out.CustomerRepository;
import com.homa.shared.outbox.OutboxPublisher;
import com.homa.shared.security.SignInTokenVerifier;
import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Wires the Customer context: its store, its event publisher, registration behind its {@code port/in} interface inside
 * a transaction, and its REST API. The Terms of Service version a customer must agree to comes from outside.
 */
@Configuration
class CustomerConfiguration implements WebMvcConfigurer {

    private final SignedInCustomerResolver signedIn;
    private final SignedInStaffResolver staff;

    CustomerConfiguration(SignedInCustomerResolver signedIn, SignedInStaffResolver staff) {
        this.signedIn = signedIn;
        this.staff = staff;
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(signedIn);
        resolvers.add(staff);
    }

    @Bean
    static SignedInStaffResolver customerSignedInStaffResolver(
            SignInTokenVerifier verifier,
            @Value("${homa.customer.support-agents:${homa.provider.support-agents:}}") List<String> staffEmails) {
        return new SignedInStaffResolver(verifier, new HashSet<>(staffEmails));
    }

    @Bean
    static SignedInCustomerResolver signedInCustomerResolver(SignInTokenVerifier verifier) {
        return new SignedInCustomerResolver(verifier);
    }

    @Bean
    CustomerRepository customerRepository(JdbcClient jdbc) {
        return new JdbcCustomers(jdbc);
    }

    @Bean
    CustomerIEPublisher customerIEPublisher(OutboxPublisher outbox) {
        return new OutboxCustomerIEPublisher(outbox);
    }

    @Bean
    CustomerRegistrar customerRegistrar(
            TransactionalUsecases transaction,
            CustomerRepository customers,
            CustomerIEPublisher publisher,
            MediaStore media,
            Clock clock,
            @Value("${homa.customer.terms-version}") String termsVersion) {
        return transaction.wrap(
                CustomerRegistrar.class, new CustomerRegister(customers, publisher, media, clock, termsVersion));
    }

    @Bean
    ProfilePhotoUploader customerProfilePhotoUploader(TransactionalUsecases transaction, MediaStore media) {
        return transaction.wrap(ProfilePhotoUploader.class, new CustomerRequestProfilePhotoUpload(media));
    }

    @Bean
    MediaStore customerMediaStore(S3Files files) {
        return new S3MediaStore(files);
    }

    @Bean
    PrivacyNotices privacyNotices(@Value("${homa.customer.terms-version}") String termsVersion) {
        return new ClasspathPrivacyNotices(termsVersion);
    }

    @Bean
    PrivacyNoticeReader privacyNoticeReader(PrivacyNotices notices) {
        return new VisitorReadPrivacyNotice(notices);
    }

    @Bean
    CustomerAccountDeleter customerAccountDeleter(
            TransactionalUsecases transaction,
            CustomerRepository customers,
            CustomerIEPublisher publisher,
            MediaStore media,
            Clock clock) {
        return transaction.wrap(
                CustomerAccountDeleter.class, new SupportDeleteCustomerAccount(customers, publisher, media, clock));
    }

    @Bean
    PersonalDataExporter customerPersonalDataExporter(
            TransactionalUsecases transaction, CustomerRepository customers, MediaStore media) {
        return transaction.wrap(PersonalDataExporter.class, new SupportExportCustomerData(customers, media));
    }

    @Bean
    PrivacyNoticeController privacyNoticeController(PrivacyNoticeReader reader) {
        return new PrivacyNoticeController(reader);
    }

    @Bean
    CustomerSupportController customerSupportController(CustomerAccountDeleter deleter) {
        return new CustomerSupportController(deleter);
    }

    @Bean
    CustomerController customerController(CustomerRegistrar registrar, ProfilePhotoUploader uploader) {
        return new CustomerController(registrar, uploader);
    }

    @Bean
    CustomerExceptionHandler customerExceptionHandler() {
        return new CustomerExceptionHandler();
    }
}
