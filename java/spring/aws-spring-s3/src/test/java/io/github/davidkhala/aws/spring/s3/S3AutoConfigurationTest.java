package io.github.davidkhala.aws.spring.s3;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import io.github.davidkhala.aws.spring.core.AwsCoreAutoConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import software.amazon.awssdk.auth.credentials.AnonymousCredentialsProvider;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

class S3AutoConfigurationTest {

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner()
          .withConfiguration(
              AutoConfigurations.of(AwsCoreAutoConfiguration.class, S3AutoConfiguration.class))
          .withBean(AwsCredentialsProvider.class, AnonymousCredentialsProvider::create);

  @Test
  void registersS3ClientAndStorageServiceWithS3Region() {
    contextRunner
        .withPropertyValues("aws.spring.s3.region=ap-east-1", "aws.spring.s3.bucket=test-bucket")
        .run(context -> {
          assertThat(context).hasSingleBean(S3Client.class);
          assertThat(context).hasSingleBean(S3StorageService.class);
          assertThat(context.getBean(S3Client.class).serviceClientConfiguration().region())
              .isEqualTo(Region.AP_EAST_1);
          assertThat(context.getBean(S3Properties.class).bucket()).isEqualTo("test-bucket");
        });
  }

  @Test
  void fallsBackToCoreRegionWhenS3RegionOmitted() {
    contextRunner
        .withPropertyValues("aws.spring.region=us-east-1")
        .run(context -> {
          assertThat(context).hasSingleBean(S3Client.class);
          assertThat(context.getBean(S3Client.class).serviceClientConfiguration().region())
              .isEqualTo(Region.US_EAST_1);
        });
  }

  @Test
  void disabledWhenPropertyIsFalse() {
    contextRunner
        .withPropertyValues("aws.spring.s3.enabled=false")
        .run(context -> {
          assertThat(context).doesNotHaveBean(S3Client.class);
          assertThat(context).doesNotHaveBean(S3StorageService.class);
        });
  }

  @Test
  void backsOffWhenCustomBeansAreProvided() {
    S3Client customClient = mock(S3Client.class);
    S3StorageService customService =
        new S3StorageService(
            customClient, new S3Properties(true, "ap-east-1", "", "", "", false, null, null));

    contextRunner
        .withPropertyValues("aws.spring.s3.region=ap-east-1")
        .withBean("customS3Client", S3Client.class, () -> customClient)
        .withBean("customS3StorageService", S3StorageService.class, () -> customService)
        .run(context -> {
          assertThat(context).hasSingleBean(S3Client.class);
          assertThat(context).hasSingleBean(S3StorageService.class);
          assertThat(context.getBean(S3Client.class)).isSameAs(customClient);
          assertThat(context.getBean(S3StorageService.class)).isSameAs(customService);
        });
  }
}
