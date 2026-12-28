package io.github.davidkhala.aws.spring.core;

import java.net.URI;
import java.time.Duration;
import java.util.Objects;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.awscore.client.builder.AwsClientBuilder;
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration;
import software.amazon.awssdk.regions.Region;

/**
 * Helper utilities for applying shared credentials, region, endpoint, and timeout settings to AWS
 * SDK for Java v2 client builders.
 */
public final class AwsClientSupport {

  private AwsClientSupport() {}

  /**
   * Configures an {@link AwsClientBuilder} with credentials, optional region/endpoint overrides,
   * and client timeouts. Service-specific values take precedence over {@link AwsProperties}.
   *
   * @param builder target AWS SDK v2 client builder
   * @param credentialsProvider credentials provider bean
   * @param awsProperties shared core AWS properties
   * @param serviceRegion optional service-specific region override
   * @param serviceEndpoint optional service-specific endpoint override
   * @param serviceApiCallTimeout optional service-specific total API call timeout
   * @param serviceApiCallAttemptTimeout optional service-specific single-attempt timeout
   * @param <B> concrete builder type
   * @param <C> concrete client type
   * @return the configured builder
   */
  public static <B extends AwsClientBuilder<B, C>, C> B configure(
      B builder,
      AwsCredentialsProvider credentialsProvider,
      AwsProperties awsProperties,
      String serviceRegion,
      String serviceEndpoint,
      Duration serviceApiCallTimeout,
      Duration serviceApiCallAttemptTimeout) {
    Objects.requireNonNull(builder, "builder must not be null");
    Objects.requireNonNull(credentialsProvider, "credentialsProvider must not be null");
    Objects.requireNonNull(awsProperties, "awsProperties must not be null");

    builder.credentialsProvider(credentialsProvider);

    String effectiveRegion = firstNonBlank(serviceRegion, awsProperties.region());
    if (!effectiveRegion.isBlank()) {
      builder.region(Region.of(effectiveRegion));
    }

    String effectiveEndpoint = firstNonBlank(serviceEndpoint, awsProperties.endpoint());
    if (!effectiveEndpoint.isBlank()) {
      builder.endpointOverride(URI.create(effectiveEndpoint));
    }

    Duration callTimeout =
        firstNonNull(
            serviceApiCallTimeout,
            awsProperties.apiCallTimeout(),
            AwsProperties.DEFAULT_API_CALL_TIMEOUT);
    Duration attemptTimeout =
        firstNonNull(
            serviceApiCallAttemptTimeout,
            awsProperties.apiCallAttemptTimeout(),
            AwsProperties.DEFAULT_API_CALL_ATTEMPT_TIMEOUT);

    ClientOverrideConfiguration overrideConfig =
        ClientOverrideConfiguration.builder()
            .apiCallTimeout(callTimeout)
            .apiCallAttemptTimeout(attemptTimeout)
            .build();
    builder.overrideConfiguration(overrideConfig);

    return builder;
  }

  private static String firstNonBlank(String primary, String fallback) {
    if (primary != null && !primary.isBlank()) {
      return primary.trim();
    }
    if (fallback != null && !fallback.isBlank()) {
      return fallback.trim();
    }
    return "";
  }

  private static Duration firstNonNull(Duration primary, Duration secondary, Duration fallback) {
    if (primary != null) {
      return primary;
    }
    if (secondary != null) {
      return secondary;
    }
    return fallback;
  }
}
