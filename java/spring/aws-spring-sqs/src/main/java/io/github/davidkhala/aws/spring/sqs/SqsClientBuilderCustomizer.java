package io.github.davidkhala.aws.spring.sqs;

import software.amazon.awssdk.services.sqs.SqsClientBuilder;

/**
 * Callback interface for customizing the auto-configured {@link SqsClientBuilder} before the {@link
 * software.amazon.awssdk.services.sqs.SqsClient} bean is built.
 */
@FunctionalInterface
public interface SqsClientBuilderCustomizer {

  /**
   * Customizes the {@link SqsClientBuilder}.
   *
   * @param builder target SQS client builder
   */
  void customize(SqsClientBuilder builder);
}
