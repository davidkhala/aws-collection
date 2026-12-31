package io.github.davidkhala.aws.spring.s3;

import software.amazon.awssdk.services.s3.S3ClientBuilder;

/**
 * Callback interface for customizing the auto-configured {@link S3ClientBuilder} before the {@link
 * software.amazon.awssdk.services.s3.S3Client} bean is built.
 */
@FunctionalInterface
public interface S3ClientBuilderCustomizer {

  /**
   * Customizes the {@link S3ClientBuilder}.
   *
   * @param builder target S3 client builder
   */
  void customize(S3ClientBuilder builder);
}
