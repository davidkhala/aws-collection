package io.github.davidkhala.aws.spring.sqs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import io.github.davidkhala.aws.spring.core.AwsCoreAutoConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import software.amazon.awssdk.auth.credentials.AnonymousCredentialsProvider;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sqs.SqsClient;

class SqsAutoConfigurationTest {

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner()
          .withConfiguration(
              AutoConfigurations.of(AwsCoreAutoConfiguration.class, SqsAutoConfiguration.class))
          .withBean(AwsCredentialsProvider.class, AnonymousCredentialsProvider::create);

  @Test
  void registersSqsClientAndSqsMessageService() {
    contextRunner
        .withPropertyValues(
            "aws.spring.sqs.region=ap-southeast-1",
            "aws.spring.sqs.queue-url=https://sqs.ap-southeast-1.amazonaws.com/1/q")
        .run(context -> {
          assertThat(context).hasSingleBean(SqsClient.class);
          assertThat(context).hasSingleBean(SqsMessageService.class);
          assertThat(context.getBean(SqsClient.class).serviceClientConfiguration().region())
              .isEqualTo(Region.AP_SOUTHEAST_1);
          assertThat(context.getBean(SqsMessageService.class).isConfigured()).isTrue();
        });
  }

  @Test
  void customizerOverridesRegion() {
    contextRunner
        .withPropertyValues("aws.spring.region=eu-west-1")
        .withBean(
            SqsClientBuilderCustomizer.class,
            () -> builder -> builder.region(Region.AP_SOUTHEAST_1))
        .run(context -> {
          assertThat(context.getBean(SqsClient.class).serviceClientConfiguration().region())
              .isEqualTo(Region.AP_SOUTHEAST_1);
        });
  }

  @Test
  void disabledWhenPropertyIsFalse() {
    contextRunner
        .withPropertyValues("aws.spring.sqs.enabled=false")
        .run(context -> {
          assertThat(context).doesNotHaveBean(SqsClient.class);
          assertThat(context).doesNotHaveBean(SqsMessageService.class);
        });
  }

  @Test
  void backsOffWhenCustomBeansAreProvided() {
    SqsClient customClient = mock(SqsClient.class);
    SqsMessageService customService = new SqsMessageService(customClient, "");

    contextRunner
        .withPropertyValues("aws.spring.sqs.region=ap-southeast-1")
        .withBean("customSqsClient", SqsClient.class, () -> customClient)
        .withBean("customSqsMessageService", SqsMessageService.class, () -> customService)
        .run(context -> {
          assertThat(context.getBean(SqsClient.class)).isSameAs(customClient);
          assertThat(context.getBean(SqsMessageService.class)).isSameAs(customService);
        });
  }
}
