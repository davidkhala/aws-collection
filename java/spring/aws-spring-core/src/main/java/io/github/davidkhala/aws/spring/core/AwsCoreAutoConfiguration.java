package io.github.davidkhala.aws.spring.core;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;

/**
 * Core Spring Boot auto-configuration registering {@link AwsProperties} and a default {@link
 * AwsCredentialsProvider} backed by {@link DefaultCredentialsProvider}.
 */
@AutoConfiguration
@EnableConfigurationProperties(AwsProperties.class)
public class AwsCoreAutoConfiguration {

  @Bean(destroyMethod = "close")
  @ConditionalOnMissingBean
  public AwsCredentialsProvider awsCredentialsProvider() {
    return DefaultCredentialsProvider.builder().build();
  }
}
