package io.github.davidkhala.aws.spring.s3;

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
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import software.amazon.awssdk.services.s3.S3Configuration;

/** Spring Boot auto-configuration for Amazon S3 ({@link S3Client} and {@link S3StorageFactory}). */
@AutoConfiguration(after = AwsCoreAutoConfiguration.class)
@ConditionalOnClass(S3Client.class)
@ConditionalOnProperty(
    prefix = "aws.spring.s3",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
@EnableConfigurationProperties(S3Properties.class)
public class S3AutoConfiguration {

  @Bean(destroyMethod = "close")
  @ConditionalOnMissingBean
  public S3Client s3Client(
      S3Properties properties,
      AwsProperties awsProperties,
      AwsCredentialsProvider credentialsProvider,
      ObjectProvider<S3ClientBuilderCustomizer> customizers) {
    S3Configuration s3Config =
        S3Configuration.builder().pathStyleAccessEnabled(properties.pathStyleAccess()).build();

    S3ClientBuilder builder =
        AwsClientSupport.configure(
                S3Client.builder(),
                credentialsProvider,
                awsProperties,
                properties.region(),
                properties.endpoint(),
                properties.apiCallTimeout(),
                properties.apiCallAttemptTimeout())
            .serviceConfiguration(s3Config);

    customizers.orderedStream().forEach(customizer -> customizer.customize(builder));

    return builder.build();
  }

  @Bean
  @ConditionalOnMissingBean
  public S3StorageFactory s3StorageFactory(S3Client s3Client, S3Properties properties) {
    return new S3StorageFactory(
        s3Client, properties.kmsKeyId(), properties.treatForbiddenAsAbsent());
  }
}
