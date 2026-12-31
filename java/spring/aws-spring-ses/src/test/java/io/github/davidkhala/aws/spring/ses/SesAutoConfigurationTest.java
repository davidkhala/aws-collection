package io.github.davidkhala.aws.spring.ses;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import io.github.davidkhala.aws.spring.core.AwsCoreAutoConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import software.amazon.awssdk.auth.credentials.AnonymousCredentialsProvider;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sesv2.SesV2Client;

class SesAutoConfigurationTest {

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner()
          .withConfiguration(
              AutoConfigurations.of(AwsCoreAutoConfiguration.class, SesAutoConfiguration.class))
          .withBean(AwsCredentialsProvider.class, AnonymousCredentialsProvider::create);

  @Test
  void registersSesV2ClientAndSesEmailService() {
    contextRunner
        .withPropertyValues(
            "aws.spring.ses.region=ap-southeast-1",
            "aws.spring.ses.from-address=noreply@example.com",
            "aws.spring.ses.configuration-set=default-set",
            "aws.spring.ses.subject-prefix=[SQCC]")
        .run(context -> {
          assertThat(context).hasSingleBean(SesV2Client.class);
          assertThat(context).hasSingleBean(SesEmailService.class);
          assertThat(context.getBean(SesV2Client.class).serviceClientConfiguration().region())
              .isEqualTo(Region.AP_SOUTHEAST_1);
          assertThat(context.getBean(SesEmailService.class).isConfigured()).isTrue();
          assertThat(context.getBean(SesProperties.class).subjectPrefix()).isEqualTo("[SQCC]");
        });
  }

  @Test
  void customizerOverridesCoreRegionAndSystemProperty() {
    String previous = System.getProperty("aws.region");
    System.setProperty("aws.region", "us-east-1");
    try {
      contextRunner
          .withPropertyValues("aws.spring.region=eu-west-1")
          .withBean(
              SesV2ClientBuilderCustomizer.class,
              () -> builder -> builder.region(Region.AP_SOUTHEAST_1))
          .run(context -> {
            assertThat(context.getBean(SesV2Client.class).serviceClientConfiguration().region())
                .isEqualTo(Region.AP_SOUTHEAST_1);
          });
    } finally {
      if (previous == null) {
        System.clearProperty("aws.region");
      } else {
        System.setProperty("aws.region", previous);
      }
    }
  }

  @Test
  void disabledWhenPropertyIsFalse() {
    contextRunner
        .withPropertyValues("aws.spring.ses.enabled=false")
        .run(context -> {
          assertThat(context).doesNotHaveBean(SesV2Client.class);
          assertThat(context).doesNotHaveBean(SesEmailService.class);
        });
  }

  @Test
  void backsOffWhenCustomBeansAreProvided() {
    SesV2Client customClient = mock(SesV2Client.class);
    SesEmailService customService = new SesEmailService(customClient, "a@b.com", "", "");

    contextRunner
        .withPropertyValues("aws.spring.ses.region=ap-southeast-1")
        .withBean("customSesV2Client", SesV2Client.class, () -> customClient)
        .withBean("customSesEmailService", SesEmailService.class, () -> customService)
        .run(context -> {
          assertThat(context).hasSingleBean(SesV2Client.class);
          assertThat(context).hasSingleBean(SesEmailService.class);
          assertThat(context.getBean(SesV2Client.class)).isSameAs(customClient);
          assertThat(context.getBean(SesEmailService.class)).isSameAs(customService);
        });
  }
}
