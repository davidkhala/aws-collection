package io.github.davidkhala.aws.spring.s3;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.davidkhala.aws.spring.core.AwsCoreAutoConfiguration;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.localstack.LocalStackContainer;
import org.testcontainers.utility.DockerImageName;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;

@Tag("integration")
@Testcontainers(disabledWithoutDocker = true)
@EnabledIfEnvironmentVariable(named = "LOCALSTACK_AUTH_TOKEN", matches = ".+")
class S3LocalStackIT {

  @Container
  static final LocalStackContainer LOCALSTACK =
      new LocalStackContainer(DockerImageName.parse("localstack/localstack:latest"))
          .withEnv(
              "LOCALSTACK_AUTH_TOKEN", System.getenv().getOrDefault("LOCALSTACK_AUTH_TOKEN", ""));

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner()
          .withConfiguration(
              AutoConfigurations.of(AwsCoreAutoConfiguration.class, S3AutoConfiguration.class))
          .withBean(
              AwsCredentialsProvider.class,
              () ->
                  StaticCredentialsProvider.create(
                      AwsBasicCredentials.create(
                          LOCALSTACK.getAccessKey(), LOCALSTACK.getSecretKey())))
          .withPropertyValues(
              "aws.spring.region=" + LOCALSTACK.getRegion(),
              "aws.spring.endpoint=" + LOCALSTACK.getEndpoint(),
              "aws.spring.s3.path-style-access=true");

  @Test
  void uploadsDownloadsAndHonoursConditionalPuts() {
    contextRunner.run(context -> {
      context
          .getBean(S3Client.class)
          .createBucket(CreateBucketRequest.builder().bucket("it-bucket").build());
      S3StorageService s3 = context.getBean(S3StorageFactory.class).forBucket("it-bucket");
      byte[] content = "hello".getBytes(StandardCharsets.UTF_8);

      assertThat(s3.exists("a.txt")).isFalse();
      assertThat(s3.uploadBytesIfAbsent("a.txt", content, "text/plain")).isPresent();
      assertThat(s3.uploadBytesIfAbsent("a.txt", content, "text/plain")).isEmpty();
      assertThat(s3.exists("a.txt")).isTrue();
      assertThat(s3.download("a.txt")).contains(content);

      s3.delete("a.txt");
      assertThat(s3.downloadOrEmpty("a.txt")).isEmpty();
    });
  }
}
