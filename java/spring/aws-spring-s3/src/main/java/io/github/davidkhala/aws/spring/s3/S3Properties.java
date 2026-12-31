package io.github.davidkhala.aws.spring.s3;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

/**
 * Environment-agnostic configuration properties for Amazon S3 access.
 *
 * @param enabled whether S3 auto-configuration is enabled (defaults to {@code true})
 * @param region optional S3-specific AWS region override
 * @param kmsKeyId optional default AWS KMS key ID or alias for server-side encryption
 * @param endpoint optional S3 endpoint override URL
 * @param pathStyleAccess whether to enable S3 path-style addressing
 * @param apiCallTimeout optional S3-specific total API call timeout
 * @param apiCallAttemptTimeout optional S3-specific single-attempt timeout
 * @param treatForbiddenAsAbsent whether HTTP 403 responses on read/exists should be treated as
 *     absent (for GetObject-only IAM policies without {@code s3:ListBucket})
 */
@ConfigurationProperties(prefix = "aws.spring.s3")
public record S3Properties(
    Boolean enabled,
    String region,
    String kmsKeyId,
    String endpoint,
    boolean pathStyleAccess,
    Duration apiCallTimeout,
    Duration apiCallAttemptTimeout,
    boolean treatForbiddenAsAbsent) {

  @ConstructorBinding
  public S3Properties {
    enabled = enabled == null ? Boolean.TRUE : enabled;
    region = region == null ? "" : region.trim();
    kmsKeyId = kmsKeyId == null ? "" : kmsKeyId.trim();
    endpoint = endpoint == null ? "" : endpoint.trim();
  }

  /**
   * Backward-compatible 7-argument constructor defaulting {@code treatForbiddenAsAbsent} to {@code
   * false}.
   */
  public S3Properties(
      Boolean enabled,
      String region,
      String kmsKeyId,
      String endpoint,
      boolean pathStyleAccess,
      Duration apiCallTimeout,
      Duration apiCallAttemptTimeout) {
    this(
        enabled,
        region,
        kmsKeyId,
        endpoint,
        pathStyleAccess,
        apiCallTimeout,
        apiCallAttemptTimeout,
        false);
  }
}
