package io.github.davidkhala.aws.spring.core;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Shared environment-agnostic configuration properties for AWS SDK for Java v2 clients.
 *
 * @param region default AWS region (blank delegates to AWS SDK region provider chain)
 * @param endpoint optional default endpoint override URL
 * @param apiCallTimeout total timeout for an API call including retries
 * @param apiCallAttemptTimeout timeout for a single HTTP attempt
 */
@ConfigurationProperties(prefix = "aws.spring")
public record AwsProperties(
    String region, String endpoint, Duration apiCallTimeout, Duration apiCallAttemptTimeout) {

  public static final Duration DEFAULT_API_CALL_TIMEOUT = Duration.ofSeconds(30);
  public static final Duration DEFAULT_API_CALL_ATTEMPT_TIMEOUT = Duration.ofSeconds(10);

  public AwsProperties {
    region = region == null ? "" : region.trim();
    endpoint = endpoint == null ? "" : endpoint.trim();
    apiCallTimeout = apiCallTimeout == null ? DEFAULT_API_CALL_TIMEOUT : apiCallTimeout;
    apiCallAttemptTimeout =
        apiCallAttemptTimeout == null ? DEFAULT_API_CALL_ATTEMPT_TIMEOUT : apiCallAttemptTimeout;
  }
}
