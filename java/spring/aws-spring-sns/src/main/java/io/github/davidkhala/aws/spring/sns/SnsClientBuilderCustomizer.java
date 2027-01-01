package io.github.davidkhala.aws.spring.sns;

import software.amazon.awssdk.services.sns.SnsClientBuilder;

/**
 * Callback interface for customizing the auto-configured {@link SnsClientBuilder} before the {@link
 * software.amazon.awssdk.services.sns.SnsClient} bean is built.
 */
@FunctionalInterface
public interface SnsClientBuilderCustomizer {

  /**
   * Customizes the {@link SnsClientBuilder}.
   *
   * @param builder target SNS client builder
   */
  void customize(SnsClientBuilder builder);
}
