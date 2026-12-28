package io.github.davidkhala.aws.spring.s3;

import java.io.InputStream;
import java.util.Objects;
import java.util.Optional;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.model.ServerSideEncryption;

/**
 * Stateless Amazon S3 object storage starter service supporting basic upload and read operations.
 */
public class S3StorageService {

  private final S3Client s3Client;
  private final S3Properties properties;

  public S3StorageService(S3Client s3Client, S3Properties properties) {
    this.s3Client = Objects.requireNonNull(s3Client, "s3Client must not be null");
    this.properties = Objects.requireNonNull(properties, "properties must not be null");
  }

  /** Uploads a byte payload to the configured default bucket ({@code aws.spring.s3.bucket}). */
  public PutObjectResponse upload(String key, byte[] content, String contentType) {
    return upload(requireDefaultBucket(), key, content, contentType);
  }

  /** Uploads a byte payload to the specified bucket and object key. */
  public PutObjectResponse upload(String bucket, String key, byte[] content, String contentType) {
    Objects.requireNonNull(content, "content must not be null");
    PutObjectRequest request = buildPutRequest(bucket, key, contentType);
    return s3Client.putObject(request, RequestBody.fromBytes(content));
  }

  /** Uploads a stream of known byte length to the specified bucket and object key. */
  public PutObjectResponse upload(
      String bucket, String key, InputStream content, long contentLength, String contentType) {
    Objects.requireNonNull(content, "content must not be null");
    if (contentLength < 0) {
      throw new IllegalArgumentException("contentLength must be >= 0");
    }
    PutObjectRequest request = buildPutRequest(bucket, key, contentType);
    return s3Client.putObject(request, RequestBody.fromInputStream(content, contentLength));
  }

  /** Downloads an object's bytes from the configured default bucket, or empty if not found. */
  public Optional<byte[]> download(String key) {
    return download(requireDefaultBucket(), key);
  }

  /** Downloads an object's bytes from the specified bucket, or empty if the key does not exist. */
  public Optional<byte[]> download(String bucket, String key) {
    String validBucket = requireBucket(bucket);
    String validKey = requireKey(key);
    try {
      return Optional.of(
          s3Client
              .getObjectAsBytes(
                  GetObjectRequest.builder().bucket(validBucket).key(validKey).build())
              .asByteArray());
    } catch (NoSuchKeyException notFound) {
      return Optional.empty();
    }
  }

  /**
   * Opens a streaming read handle for an object, or empty if the key does not exist. Callers must
   * close the returned {@link ResponseInputStream}.
   */
  public Optional<ResponseInputStream<GetObjectResponse>> openStream(String bucket, String key) {
    String validBucket = requireBucket(bucket);
    String validKey = requireKey(key);
    try {
      return Optional.of(
          s3Client.getObject(GetObjectRequest.builder().bucket(validBucket).key(validKey).build()));
    } catch (NoSuchKeyException notFound) {
      return Optional.empty();
    }
  }

  /** Returns {@code true} if the object exists in the specified bucket. */
  public boolean exists(String bucket, String key) {
    String validBucket = requireBucket(bucket);
    String validKey = requireKey(key);
    try {
      s3Client.headObject(HeadObjectRequest.builder().bucket(validBucket).key(validKey).build());
      return true;
    } catch (NoSuchKeyException notFound) {
      return false;
    } catch (S3Exception ex) {
      if (ex.statusCode() == 404) {
        return false;
      }
      throw ex;
    }
  }

  private PutObjectRequest buildPutRequest(String bucket, String key, String contentType) {
    String validBucket = requireBucket(bucket);
    String validKey = requireKey(key);
    PutObjectRequest.Builder builder = PutObjectRequest.builder().bucket(validBucket).key(validKey);
    if (contentType != null && !contentType.isBlank()) {
      builder.contentType(contentType.trim());
    }
    if (!properties.kmsKeyId().isBlank()) {
      builder.serverSideEncryption(ServerSideEncryption.AWS_KMS).ssekmsKeyId(properties.kmsKeyId());
    }
    return builder.build();
  }

  private String requireDefaultBucket() {
    if (properties.bucket().isBlank()) {
      throw new IllegalStateException("aws.spring.s3.bucket is not configured");
    }
    return properties.bucket();
  }

  private static String requireBucket(String bucket) {
    if (bucket == null || bucket.isBlank()) {
      throw new IllegalArgumentException("bucket must not be blank");
    }
    return bucket.trim();
  }

  private static String requireKey(String key) {
    if (key == null || key.isBlank()) {
      throw new IllegalArgumentException("key must not be blank");
    }
    String trimmed = key.trim();
    if (trimmed.startsWith("/")
        || trimmed.contains("\\")
        || trimmed.contains("..")
        || trimmed.indexOf('\0') >= 0) {
      throw new IllegalArgumentException("unsafe S3 object key: " + trimmed);
    }
    return trimmed;
  }
}
