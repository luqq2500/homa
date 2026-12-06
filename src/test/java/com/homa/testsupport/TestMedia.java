package com.homa.testsupport;

import com.homa.shared.media.S3Files;
import java.net.URI;
import java.time.Duration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;

/** One S3 stand-in (S3Mock) for the whole test run, started on first use and stopped when the JVM exits. */
public final class TestMedia {

    public static final String BUCKET = "homa-test";
    public static final String REGION = "ap-southeast-5";
    public static final String ACCESS_KEY = "test-access";
    public static final String SECRET_KEY = "test-secret";

    private static final GenericContainer<?> S3 = new GenericContainer<>("adobe/s3mock:latest")
            .withExposedPorts(9090)
            .withEnv("COM_ADOBE_TESTING_S3MOCK_STORE_INITIAL_BUCKETS", BUCKET)
            .withEnv("initialBuckets", BUCKET)
            .waitingFor(Wait.forHttp("/").forStatusCode(200));

    static {
        S3.start();
    }

    private TestMedia() {}

    public static String endpoint() {
        return "http://" + S3.getHost() + ":" + S3.getMappedPort(9090);
    }

    /** The bucket, opened the way the application opens it. */
    public static S3Files files() {
        return S3Files.open(
                BUCKET,
                REGION,
                URI.create(endpoint()),
                StaticCredentialsProvider.create(AwsBasicCredentials.create(ACCESS_KEY, SECRET_KEY)),
                Duration.ofMinutes(10),
                Duration.ofMinutes(15),
                10L * 1024 * 1024);
    }
}
