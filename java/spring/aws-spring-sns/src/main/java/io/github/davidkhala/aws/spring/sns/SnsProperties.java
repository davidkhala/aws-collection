package io.github.davidkhala.aws.spring.sns;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Environment-agnostic configuration properties for Amazon SNS.
 *
 * @param enabled whether SNS auto-configuration is enabled (defaults to {@code true})
 * @param region optional SNS-specific AWS region override
 * @param endpoint optional SNS endpoint override URL
 * @param topicArn default topic ARN used by {@link SnsPublisher}
 * @param apiCallTimeout optional SNS-specific total API call timeout
 * @param apiCallAttemptTimeout optional SNS-specific single-attempt timeout
 */
@ConfigurationProperties(prefix = "aws.spring.sns")
public record SnsProperties(
    Boolean enabled,
    String region,
    String endpoint,
    String topicArn,
    Duration apiCallTimeout,
    Duration apiCallAttemptTimeout) {

  public SnsProperties {
    enabled = enabled == null ? Boolean.TRUE : enabled;
    region = region == null ? "" : region.trim();
    endpoint = endpoint == null ? "" : endpoint.trim();
    topicArn = topicArn == null ? "" : topicArn.trim();
  }
}
