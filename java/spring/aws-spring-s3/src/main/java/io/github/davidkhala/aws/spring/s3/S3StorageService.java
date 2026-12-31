package io.github.davidkhala.aws.spring.s3;

import java.io.InputStream;
import java.util.Objects;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.exception.SdkException;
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

  private static final Logger log = LoggerFactory.getLogger(S3StorageService.class);

  private final S3Client s3Client;
  private final String bucket;
  private final String kmsKeyId;
  private final boolean treatForbiddenAsAbsent;

  /**
   * Creates a storage service bound to a specific S3 bucket.
   *
   * @param s3Client configured AWS SDK v2 S3 client
   * @param bucket target S3 bucket name (must not be blank)
   * @param kmsKeyId optional AWS KMS key ID or alias for server-side encryption
   */
  public S3StorageService(S3Client s3Client, String bucket, String kmsKeyId) {
    this(s3Client, bucket, kmsKeyId, false);
  }

  /**
   * Creates a storage service bound to a specific S3 bucket with configurable 403-as-absent
   * handling.
   *
   * @param s3Client configured AWS SDK v2 S3 client
   * @param bucket target S3 bucket name (must not be blank)
   * @param kmsKeyId optional AWS KMS key ID or alias for server-side encryption
   * @param treatForbiddenAsAbsent whether HTTP 403 on read/exists is treated as absent
   */
  public S3StorageService(
      S3Client s3Client, String bucket, String kmsKeyId, boolean treatForbiddenAsAbsent) {
    this.s3Client = Objects.requireNonNull(s3Client, "s3Client must not be null");
    this.bucket = requireBucket(bucket);
    this.kmsKeyId = kmsKeyId == null ? "" : kmsKeyId.trim();
    this.treatForbiddenAsAbsent = treatForbiddenAsAbsent;
  }

  /** Returns the S3 bucket name bound to this service instance. */
  public String bucket() {
    return bucket;
  }

  /** Returns the canonical {@code s3://<bucket>/<key>} URI for logging and diagnostics. */
  public String uri(String key) {
    String cleanKey = key == null ? "" : key.trim();
    return "s3://" + bucket + "/" + cleanKey;
  }

  /** Uploads a byte payload to the bound bucket under the specified object key. */
  public PutObjectResponse uploadBytes(String key, byte[] content, String contentType) {
    Objects.requireNonNull(content, "content must not be null");
    PutObjectRequest request = buildPutRequest(key, contentType, false);
    return s3Client.putObject(request, RequestBody.fromBytes(content));
  }

  /**
   * Conditionally uploads a byte payload only if the key does not already exist ({@code
   * If-None-Match: *}).
   *
   * @return the {@link PutObjectResponse}, or empty if the object already exists (HTTP 412 / {@code
   *     PreconditionFailed})
   */
  public Optional<PutObjectResponse> uploadBytesIfAbsent(
      String key, byte[] content, String contentType) {
    Objects.requireNonNull(content, "content must not be null");
    PutObjectRequest request = buildPutRequest(key, contentType, true);
    return executePutIfAbsent(request, RequestBody.fromBytes(content));
  }

  /** Uploads a stream of known byte length to the bound bucket under the specified object key. */
  public PutObjectResponse uploadStream(
      String key, InputStream content, long contentLength, String contentType) {
    Objects.requireNonNull(content, "content must not be null");
    if (contentLength < 0) {
      throw new IllegalArgumentException("contentLength must be >= 0");
    }
    PutObjectRequest request = buildPutRequest(key, contentType, false);
    return s3Client.putObject(request, RequestBody.fromInputStream(content, contentLength));
  }

  /**
   * Conditionally uploads a stream of known byte length only if the key does not already exist
   * ({@code If-None-Match: *}).
   *
   * @return the {@link PutObjectResponse}, or empty if the object already exists (HTTP 412 / {@code
   *     PreconditionFailed})
   */
  public Optional<PutObjectResponse> uploadStreamIfAbsent(
      String key, InputStream content, long contentLength, String contentType) {
    Objects.requireNonNull(content, "content must not be null");
    if (contentLength < 0) {
      throw new IllegalArgumentException("contentLength must be >= 0");
    }
    PutObjectRequest request = buildPutRequest(key, contentType, true);
    return executePutIfAbsent(request, RequestBody.fromInputStream(content, contentLength));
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
    } catch (S3Exception ex) {
      if (isAbsent(ex, "GetObject", validKey)) {
        return Optional.empty();
      }
      throw ex;
    }
  }

  /**
   * Downloads an object's bytes as {@link #download(String)}, but logs any {@link SdkException}
   * (class and URI only) and returns empty instead of throwing.
   */
  public Optional<byte[]> downloadOrEmpty(String key) {
    try {
      return download(key);
    } catch (SdkException failed) {
      log.warn("S3 read of {} failed ({})", uri(key), failed.getClass().getSimpleName());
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
    } catch (S3Exception ex) {
      if (isAbsent(ex, "GetObject", validKey)) {
        return Optional.empty();
      }
      throw ex;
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
      if (isAbsent(ex, "HeadObject", validKey)) {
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

  private Optional<PutObjectResponse> executePutIfAbsent(
      PutObjectRequest request, RequestBody body) {
    try {
      return Optional.of(s3Client.putObject(request, body));
    } catch (S3Exception ex) {
      if (isPreconditionFailed(ex)) {
        return Optional.empty();
      }
      throw ex;
    }
  }

  private boolean isAbsent(S3Exception ex, String operation, String key) {
    if (ex.statusCode() == 404) {
      return true;
    }
    if (treatForbiddenAsAbsent && ex.statusCode() == 403) {
      log.warn(
          "S3 {} returned 403 for {} (missing object without s3:ListBucket, or access denied); "
              + "treating as absent",
          operation,
          uri(key));
      return true;
    }
    return false;
  }

  private static boolean isPreconditionFailed(S3Exception ex) {
    return ex.statusCode() == 412
        || (ex.awsErrorDetails() != null
            && "PreconditionFailed".equals(ex.awsErrorDetails().errorCode()));
  }

  private PutObjectRequest buildPutRequest(String key, String contentType, boolean ifNoneMatch) {
    String validKey = requireKey(key);
    PutObjectRequest.Builder builder = PutObjectRequest.builder().bucket(bucket).key(validKey);
    if (ifNoneMatch) {
      builder.ifNoneMatch("*");
    }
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
