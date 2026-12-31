package io.github.davidkhala.aws.spring.s3;

import java.util.Objects;
import java.util.Optional;
import software.amazon.awssdk.services.s3.S3Client;

/**
 * Factory for creating bucket-bound {@link S3StorageService} instances backed by a shared {@link
 * S3Client} and optional default KMS key ID.
 */
public class S3StorageFactory {

  private final S3Client s3Client;
  private final String defaultKmsKeyId;
  private final boolean treatForbiddenAsAbsent;

  /**
   * Creates a factory sharing an {@link S3Client} and optional default KMS key ID.
   *
   * @param s3Client shared AWS SDK v2 S3 client
   * @param defaultKmsKeyId optional default KMS key ID or alias (blank disables default KMS)
   */
  public S3StorageFactory(S3Client s3Client, String defaultKmsKeyId) {
    this(s3Client, defaultKmsKeyId, false);
  }

  /**
   * Creates a factory sharing an {@link S3Client}, optional default KMS key ID, and 403-as-absent
   * handling flag.
   *
   * @param s3Client shared AWS SDK v2 S3 client
   * @param defaultKmsKeyId optional default KMS key ID or alias (blank disables default KMS)
   * @param treatForbiddenAsAbsent whether HTTP 403 on read/exists is treated as absent
   */
  public S3StorageFactory(
      S3Client s3Client, String defaultKmsKeyId, boolean treatForbiddenAsAbsent) {
    this.s3Client = Objects.requireNonNull(s3Client, "s3Client must not be null");
    this.defaultKmsKeyId = defaultKmsKeyId == null ? "" : defaultKmsKeyId.trim();
    this.treatForbiddenAsAbsent = treatForbiddenAsAbsent;
  }

  /**
   * Creates an {@link S3StorageService} bound to the given bucket using the factory's default KMS
   * key ID.
   *
   * @param bucket target S3 bucket name
   * @return bucket-bound storage service
   */
  public S3StorageService forBucket(String bucket) {
    return new S3StorageService(s3Client, bucket, defaultKmsKeyId, treatForbiddenAsAbsent);
  }

  /**
   * Creates an {@link S3StorageService} bound to the given bucket if {@code bucket} is non-blank,
   * or empty otherwise.
   *
   * @param bucket optional target S3 bucket name
   * @return bucket-bound storage service, or empty when bucket is null or blank
   */
  public Optional<S3StorageService> forBucketIfConfigured(String bucket) {
    if (bucket == null || bucket.isBlank()) {
      return Optional.empty();
    }
    return Optional.of(forBucket(bucket));
  }

  /**
   * Creates an {@link S3StorageService} bound to the given bucket with an explicit KMS key ID.
   *
   * @param bucket target S3 bucket name
   * @param kmsKeyId AWS KMS key ID or alias (blank disables KMS encryption)
   * @return bucket-bound storage service
   */
  public S3StorageService forBucketWithKms(String bucket, String kmsKeyId) {
    return new S3StorageService(s3Client, bucket, kmsKeyId, treatForbiddenAsAbsent);
  }
}
