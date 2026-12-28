package io.github.davidkhala.aws.spring.s3;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Environment-agnostic configuration properties for Amazon S3 access.
 *
 * @param enabled whether S3 auto-configuration is enabled (defaults to {@code true})
 * @param region optional S3-specific AWS region override
 * @param bucket optional default bucket name
 * @param kmsKeyId optional AWS KMS key ID or alias for server-side encryption
 * @param endpoint optional S3 endpoint override URL
 * @param pathStyleAccess whether to enable S3 path-style addressing
 * @param apiCallTimeout optional S3-specific total API call timeout
 * @param apiCallAttemptTimeout optional S3-specific single-attempt timeout
 */
@ConfigurationProperties(prefix = "aws.spring.s3")
public record S3Properties(
    Boolean enabled,
    String region,
    String bucket,
    String kmsKeyId,
    String endpoint,
    boolean pathStyleAccess,
    Duration apiCallTimeout,
    Duration apiCallAttemptTimeout) {

  public S3Properties {
    enabled = enabled == null ? Boolean.TRUE : enabled;
    region = region == null ? "" : region.trim();
    bucket = bucket == null ? "" : bucket.trim();
    kmsKeyId = kmsKeyId == null ? "" : kmsKeyId.trim();
    endpoint = endpoint == null ? "" : endpoint.trim();
  }
}
