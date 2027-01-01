package io.github.davidkhala.aws.spring.ses;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.davidkhala.aws.spring.core.AwsCoreAutoConfiguration;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.services.sesv2.model.SendEmailResponse;

/** Runs against aws-ses-v2-local (https://github.com/domdomegg/aws-ses-v2-local). */
@Tag("integration")
@Testcontainers(disabledWithoutDocker = true)
class SesLocalIT {

  private static final int PORT = 8005;

  @Container
  static final GenericContainer<?> SES_LOCAL =
      new GenericContainer<>("ghcr.io/domdomegg/aws-ses-v2-local:latest")
          .withExposedPorts(PORT)
          .waitingFor(Wait.forHttp("/health-check").forPort(PORT));

  private static String endpoint() {
    return "http://" + SES_LOCAL.getHost() + ":" + SES_LOCAL.getMappedPort(PORT);
  }

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner()
          .withConfiguration(
              AutoConfigurations.of(AwsCoreAutoConfiguration.class, SesAutoConfiguration.class))
          .withBean(
              AwsCredentialsProvider.class,
              () -> StaticCredentialsProvider.create(AwsBasicCredentials.create("test", "test")))
          .withPropertyValues(
              "aws.spring.region=us-east-1",
              "aws.spring.endpoint=" + endpoint(),
              "aws.spring.ses.from-address=noreply@example.com");

  @Test
  void sendsEmailThatLocalSesRecords() {
    contextRunner.run(context -> {
      SendEmailResponse response =
          context
              .getBean(SesEmailService.class)
              .send(SesEmailRequest.html(List.of("user@example.com"), "Local notice", "<p>Hi</p>"));

      assertThat(response.messageId()).isNotBlank();
      HttpResponse<String> store =
          HttpClient.newHttpClient()
              .send(
                  HttpRequest.newBuilder(URI.create(endpoint() + "/store")).build(),
                  HttpResponse.BodyHandlers.ofString());
      assertThat(store.body()).contains("Local notice").contains("user@example.com");
    });
  }
}
