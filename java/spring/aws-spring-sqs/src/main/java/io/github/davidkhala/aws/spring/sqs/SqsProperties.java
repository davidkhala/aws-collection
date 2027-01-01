package io.github.davidkhala.aws.spring.sqs;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Environment-agnostic configuration properties for Amazon SQS.
 *
 * @param enabled whether SQS auto-configuration is enabled (defaults to {@code true})
 * @param region optional SQS-specific AWS region override
 * @param endpoint optional SQS endpoint override URL
 * @param queueUrl default queue URL used by {@link SqsMessageService}
 * @param apiCallTimeout optional SQS-specific total API call timeout
 * @param apiCallAttemptTimeout optional SQS-specific single-attempt timeout
 */
@ConfigurationProperties(prefix = "aws.spring.sqs")
public record SqsProperties(
    Boolean enabled,
    String region,
    String endpoint,
    String queueUrl,
    Duration apiCallTimeout,
    Duration apiCallAttemptTimeout) {

  public SqsProperties {
    enabled = enabled == null ? Boolean.TRUE : enabled;
    region = region == null ? "" : region.trim();
    endpoint = endpoint == null ? "" : endpoint.trim();
    queueUrl = queueUrl == null ? "" : queueUrl.trim();
  }
}
