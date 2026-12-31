package io.github.davidkhala.aws.spring.ses;

import io.github.davidkhala.aws.spring.core.AwsClientSupport;
import io.github.davidkhala.aws.spring.core.AwsCoreAutoConfiguration;
import io.github.davidkhala.aws.spring.core.AwsProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.services.sesv2.SesV2Client;
import software.amazon.awssdk.services.sesv2.SesV2ClientBuilder;

/**
 * Spring Boot auto-configuration for Amazon SES v2 ({@link SesV2Client} and {@link
 * SesEmailService}).
 */
@AutoConfiguration(after = AwsCoreAutoConfiguration.class)
@ConditionalOnClass(SesV2Client.class)
@ConditionalOnProperty(
    prefix = "aws.spring.ses",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
@EnableConfigurationProperties(SesProperties.class)
public class SesAutoConfiguration {

  @Bean(destroyMethod = "close")
  @ConditionalOnMissingBean
  public SesV2Client sesV2Client(
      SesProperties properties,
      AwsProperties awsProperties,
      AwsCredentialsProvider credentialsProvider,
      ObjectProvider<SesV2ClientBuilderCustomizer> customizers) {
    SesV2ClientBuilder builder =
        AwsClientSupport.configure(
            SesV2Client.builder(),
            credentialsProvider,
            awsProperties,
            properties.region(),
            properties.endpoint(),
            properties.apiCallTimeout(),
            properties.apiCallAttemptTimeout());

    customizers.orderedStream().forEach(customizer -> customizer.customize(builder));

    return builder.build();
  }

  @Bean
  @ConditionalOnMissingBean
  public SesEmailService sesEmailService(SesV2Client sesV2Client, SesProperties properties) {
    return new SesEmailService(sesV2Client, properties);
  }
}
