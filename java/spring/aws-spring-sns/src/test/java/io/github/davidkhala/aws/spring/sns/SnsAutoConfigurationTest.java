package io.github.davidkhala.aws.spring.sns;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import io.github.davidkhala.aws.spring.core.AwsCoreAutoConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import software.amazon.awssdk.auth.credentials.AnonymousCredentialsProvider;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sns.SnsClient;

class SnsAutoConfigurationTest {

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner()
          .withConfiguration(
              AutoConfigurations.of(AwsCoreAutoConfiguration.class, SnsAutoConfiguration.class))
          .withBean(AwsCredentialsProvider.class, AnonymousCredentialsProvider::create);

  @Test
  void registersSnsClientAndSnsPublisher() {
    contextRunner
        .withPropertyValues(
            "aws.spring.sns.region=ap-southeast-1",
            "aws.spring.sns.topic-arn=arn:aws:sns:ap-southeast-1:1:t")
        .run(context -> {
          assertThat(context).hasSingleBean(SnsClient.class);
          assertThat(context).hasSingleBean(SnsPublisher.class);
          assertThat(context.getBean(SnsClient.class).serviceClientConfiguration().region())
              .isEqualTo(Region.AP_SOUTHEAST_1);
          assertThat(context.getBean(SnsPublisher.class).isConfigured()).isTrue();
        });
  }

  @Test
  void customizerOverridesRegion() {
    contextRunner
        .withPropertyValues("aws.spring.region=eu-west-1")
        .withBean(
            SnsClientBuilderCustomizer.class,
            () -> builder -> builder.region(Region.AP_SOUTHEAST_1))
        .run(context -> {
          assertThat(context.getBean(SnsClient.class).serviceClientConfiguration().region())
              .isEqualTo(Region.AP_SOUTHEAST_1);
        });
  }

  @Test
  void disabledWhenPropertyIsFalse() {
    contextRunner
        .withPropertyValues("aws.spring.sns.enabled=false")
        .run(context -> {
          assertThat(context).doesNotHaveBean(SnsClient.class);
          assertThat(context).doesNotHaveBean(SnsPublisher.class);
        });
  }

  @Test
  void backsOffWhenCustomBeansAreProvided() {
    SnsClient customClient = mock(SnsClient.class);
    SnsPublisher customPublisher = new SnsPublisher(customClient, "");

    contextRunner
        .withPropertyValues("aws.spring.sns.region=ap-southeast-1")
        .withBean("customSnsClient", SnsClient.class, () -> customClient)
        .withBean("customSnsPublisher", SnsPublisher.class, () -> customPublisher)
        .run(context -> {
          assertThat(context.getBean(SnsClient.class)).isSameAs(customClient);
          assertThat(context.getBean(SnsPublisher.class)).isSameAs(customPublisher);
        });
  }
}
