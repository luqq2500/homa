package com.homa.shared.media;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/**
 * Photos in an S3 bucket. A person uploads straight to S3 through a signed link, so a photo never passes through the
 * application (a Lambda cannot take a request of more than a few megabytes). The link allows one file of the stated type
 * and size, for a short time. What is stored is only ever read back through another short signed link.
 *
 * <p>Each context keeps its own files under its own prefix, through its own {@code MediaStore}; this class is only the
 * S3 side of it.
 */
public final class S3Files {

    /** Where to put one file, what to send with it, and the key to quote afterwards. */
    public record Slot(String key, String url, String contentType, Instant expiresAt) {}

    /** A photo is one of these image types. */
    static final Set<String> IMAGE_TYPES = Set.of("image/jpeg", "image/png", "image/webp", "image/heic");

    private final S3Client client;
    private final S3Presigner presigner;
    private final String bucket;
    private final Duration uploadWindow;
    private final Duration viewWindow;
    private final long mostBytes;

    public S3Files(
            S3Client client,
            S3Presigner presigner,
            String bucket,
            Duration uploadWindow,
            Duration viewWindow,
            long mostBytes) {
        this.client = client;
        this.presigner = presigner;
        this.bucket = bucket;
        this.uploadWindow = uploadWindow;
        this.viewWindow = viewWindow;
        this.mostBytes = mostBytes;
    }

    /**
     * Opens a bucket. {@code endpoint} is empty for AWS itself, and an address for a stand-in such as S3Mock, which
     * is reached by path instead of by host name.
     */
    public static S3Files open(
            String bucket,
            String region,
            URI endpoint,
            AwsCredentialsProvider credentials,
            Duration uploadWindow,
            Duration viewWindow,
            long mostBytes) {
        S3Configuration paths = S3Configuration.builder().pathStyleAccessEnabled(endpoint != null).build();
        var client = S3Client.builder()
                .httpClient(UrlConnectionHttpClient.create())
                .region(Region.of(region))
                .credentialsProvider(credentials)
                .serviceConfiguration(paths);
        var presigner = S3Presigner.builder()
                .region(Region.of(region))
                .credentialsProvider(credentials)
                .serviceConfiguration(paths);
        if (endpoint != null) {
            client.endpointOverride(endpoint);
            presigner.endpointOverride(endpoint);
        }
        return new S3Files(client.build(), presigner.build(), bucket, uploadWindow, viewWindow, mostBytes);
    }

    /** A new key under {@code prefix}, and a signed link to upload one file of this type and size to it. */
    public Slot slot(String prefix, String contentType, long sizeBytes) {
        if (!IMAGE_TYPES.contains(contentType)) {
            throw new IllegalArgumentException("A photo is a JPEG, PNG, WebP or HEIC image");
        }
        if (sizeBytes < 1 || sizeBytes > mostBytes) {
            throw new IllegalArgumentException("A photo is at most " + mostBytes / (1024 * 1024) + " MB");
        }
        String key = prefix + "/" + UUID.randomUUID();
        PutObjectRequest put = PutObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .contentType(contentType)
                .contentLength(sizeBytes)
                .build();
        var signed = presigner.presignPutObject(request -> request.signatureDuration(uploadWindow).putObjectRequest(put));
        return new Slot(key, signed.url().toString(), contentType, signed.expiration());
    }

    /** Whether a file was uploaded under this key. */
    public boolean exists(String key) {
        try {
            client.headObject(HeadObjectRequest.builder().bucket(bucket).key(key).build());
            return true;
        } catch (NoSuchKeyException e) {
            return false;
        }
    }

    /** A signed link to read the file, for a short time. */
    public String viewUrl(String key) {
        GetObjectRequest get = GetObjectRequest.builder().bucket(bucket).key(key).build();
        return presigner
                .presignGetObject(request -> request.signatureDuration(viewWindow).getObjectRequest(get))
                .url()
                .toString();
    }

    /** Removes the file. A file that is not there is already gone. */
    public void delete(String key) {
        client.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(key).build());
    }
}
