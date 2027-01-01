package io.github.davidkhala.aws.spring.sns;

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
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sns.SnsClientBuilder;

/** Spring Boot auto-configuration for Amazon SNS ({@link SnsClient} and {@link SnsPublisher}). */
@AutoConfiguration(after = AwsCoreAutoConfiguration.class)
@ConditionalOnClass(SnsClient.class)
@ConditionalOnProperty(
    prefix = "aws.spring.sns",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
@EnableConfigurationProperties(SnsProperties.class)
public class SnsAutoConfiguration {

  @Bean(destroyMethod = "close")
  @ConditionalOnMissingBean
  public SnsClient snsClient(
      SnsProperties properties,
      AwsProperties awsProperties,
      AwsCredentialsProvider credentialsProvider,
      ObjectProvider<SnsClientBuilderCustomizer> customizers) {
    SnsClientBuilder builder =
        AwsClientSupport.configure(
            SnsClient.builder(),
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
  public SnsPublisher snsPublisher(SnsClient snsClient, SnsProperties properties) {
    return new SnsPublisher(snsClient, properties.topicArn());
  }
}
