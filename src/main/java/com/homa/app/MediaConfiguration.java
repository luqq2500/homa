package com.homa.app;

import com.homa.shared.media.S3Files;
import java.net.URI;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;

/**
 * Where the photos are kept: one S3 bucket, shared by every context, each under its own prefix. On AWS the app signs in
 * with its own role. A stand-in such as S3Mock is reached by setting an endpoint and a pair of keys.
 */
@Configuration
class MediaConfiguration {

    @Bean
    S3Files s3Files(
            @Value("${homa.media.bucket}") String bucket,
            @Value("${homa.media.region}") String region,
            @Value("${homa.media.endpoint:}") String endpoint,
            @Value("${homa.media.access-key:}") String accessKey,
            @Value("${homa.media.secret-key:}") String secretKey,
            @Value("${homa.media.upload-window:PT10M}") Duration uploadWindow,
            @Value("${homa.media.view-window:PT15M}") Duration viewWindow,
            @Value("${homa.media.max-bytes:10485760}") long mostBytes) {
        AwsCredentialsProvider credentials = accessKey.isBlank()
                ? DefaultCredentialsProvider.builder().build()
                : StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey));
        return S3Files.open(
                bucket,
                region,
                endpoint.isBlank() ? null : URI.create(endpoint),
                credentials,
                uploadWindow,
                viewWindow,
                mostBytes);
    }
}
