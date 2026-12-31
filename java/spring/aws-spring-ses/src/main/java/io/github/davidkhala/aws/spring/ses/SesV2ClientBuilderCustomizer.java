package io.github.davidkhala.aws.spring.ses;

import software.amazon.awssdk.services.sesv2.SesV2ClientBuilder;

/**
 * Callback interface for customizing the auto-configured {@link SesV2ClientBuilder} before the
 * {@link software.amazon.awssdk.services.sesv2.SesV2Client} bean is built.
 */
@FunctionalInterface
public interface SesV2ClientBuilderCustomizer {

  /**
   * Customizes the {@link SesV2ClientBuilder}.
   *
   * @param builder target SES v2 client builder
   */
  void customize(SesV2ClientBuilder builder);
}
