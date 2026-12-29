package io.github.davidkhala.aws.spring.s3;

import java.io.InputStream;
import java.util.Objects;
import java.util.Optional;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectResponse;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.model.ServerSideEncryption;

/**
 * Stateless Amazon S3 object storage service bound to a single bucket configured at construction
 * time.
 */
public class S3StorageService {

  private final S3Client s3Client;
  private final String bucket;
  private final String kmsKeyId;

  /**
   * Creates a storage service bound to a specific S3 bucket.
   *
   * @param s3Client configured AWS SDK v2 S3 client
   * @param bucket target S3 bucket name (must not be blank)
   * @param kmsKeyId optional AWS KMS key ID or alias for server-side encryption
   */
  public S3StorageService(S3Client s3Client, String bucket, String kmsKeyId) {
    this.s3Client = Objects.requireNonNull(s3Client, "s3Client must not be null");
    this.bucket = requireBucket(bucket);
    this.kmsKeyId = kmsKeyId == null ? "" : kmsKeyId.trim();
  }

  /** Returns the S3 bucket name bound to this service instance. */
  public String bucket() {
    return bucket;
  }

  /** Uploads a byte payload to the bound bucket under the specified object key. */
  public PutObjectResponse uploadBytes(String key, byte[] content, String contentType) {
    Objects.requireNonNull(content, "content must not be null");
    PutObjectRequest request = buildPutRequest(key, contentType);
    return s3Client.putObject(request, RequestBody.fromBytes(content));
  }

  /** Uploads a stream of known byte length to the bound bucket under the specified object key. */
  public PutObjectResponse uploadStream(
      String key, InputStream content, long contentLength, String contentType) {
    Objects.requireNonNull(content, "content must not be null");
    if (contentLength < 0) {
      throw new IllegalArgumentException("contentLength must be >= 0");
    }
    PutObjectRequest request = buildPutRequest(key, contentType);
    return s3Client.putObject(request, RequestBody.fromInputStream(content, contentLength));
  }

  /** Downloads an object's bytes from the bound bucket, or empty if the key does not exist. */
  public Optional<byte[]> download(String key) {
    String validKey = requireKey(key);
    try {
      return Optional.of(
          s3Client
              .getObjectAsBytes(GetObjectRequest.builder().bucket(bucket).key(validKey).build())
              .asByteArray());
    } catch (NoSuchKeyException notFound) {
      return Optional.empty();
    }
  }

  /**
   * Opens a streaming read handle for an object in the bound bucket, or empty if the key does not
   * exist. Callers must close the returned {@link ResponseInputStream}.
   */
  public Optional<ResponseInputStream<GetObjectResponse>> openStream(String key) {
    String validKey = requireKey(key);
    try {
      return Optional.of(
          s3Client.getObject(GetObjectRequest.builder().bucket(bucket).key(validKey).build()));
    } catch (NoSuchKeyException notFound) {
      return Optional.empty();
    }
  }

  /** Returns {@code true} if the object exists in the bound bucket. */
  public boolean exists(String key) {
    String validKey = requireKey(key);
    try {
      s3Client.headObject(HeadObjectRequest.builder().bucket(bucket).key(validKey).build());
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

  /** Deletes an object from the bound bucket. */
  public DeleteObjectResponse delete(String key) {
    String validKey = requireKey(key);
    return s3Client.deleteObject(
        DeleteObjectRequest.builder().bucket(bucket).key(validKey).build());
  }

  private PutObjectRequest buildPutRequest(String key, String contentType) {
    String validKey = requireKey(key);
    PutObjectRequest.Builder builder = PutObjectRequest.builder().bucket(bucket).key(validKey);
    if (contentType != null && !contentType.isBlank()) {
      builder.contentType(contentType.trim());
    }
    if (!kmsKeyId.isBlank()) {
      builder.serverSideEncryption(ServerSideEncryption.AWS_KMS).ssekmsKeyId(kmsKeyId);
    }
    return builder.build();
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
