package io.github.davidkhala.aws.spring.sqs;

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
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.SqsClientBuilder;

/**
 * Spring Boot auto-configuration for Amazon SQS ({@link SqsClient} and {@link SqsMessageService}).
 */
@AutoConfiguration(after = AwsCoreAutoConfiguration.class)
@ConditionalOnClass(SqsClient.class)
@ConditionalOnProperty(
    prefix = "aws.spring.sqs",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
@EnableConfigurationProperties(SqsProperties.class)
public class SqsAutoConfiguration {

  @Bean(destroyMethod = "close")
  @ConditionalOnMissingBean
  public SqsClient sqsClient(
      SqsProperties properties,
      AwsProperties awsProperties,
      AwsCredentialsProvider credentialsProvider,
      ObjectProvider<SqsClientBuilderCustomizer> customizers) {
    SqsClientBuilder builder =
        AwsClientSupport.configure(
            SqsClient.builder(),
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
  public SqsMessageService sqsMessageService(SqsClient sqsClient, SqsProperties properties) {
    return new SqsMessageService(sqsClient, properties.queueUrl());
  }
}
