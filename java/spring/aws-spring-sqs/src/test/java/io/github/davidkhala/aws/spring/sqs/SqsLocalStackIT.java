package io.github.davidkhala.aws.spring.sqs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.davidkhala.aws.spring.core.AwsCoreAutoConfiguration;
import java.time.Duration;
import java.util.List;
import java.util.Map;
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
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.CreateQueueRequest;
import software.amazon.awssdk.services.sqs.model.Message;
import software.amazon.awssdk.services.sqs.model.QueueAttributeName;

@Tag("integration")
@Testcontainers(disabledWithoutDocker = true)
@EnabledIfEnvironmentVariable(named = "LOCALSTACK_AUTH_TOKEN", matches = ".+")
class SqsLocalStackIT {

  @Container
  static final LocalStackContainer LOCALSTACK =
      new LocalStackContainer(DockerImageName.parse("localstack/localstack:latest"))
          .withEnv(
              "LOCALSTACK_AUTH_TOKEN", System.getenv().getOrDefault("LOCALSTACK_AUTH_TOKEN", ""));

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner()
          .withConfiguration(
              AutoConfigurations.of(AwsCoreAutoConfiguration.class, SqsAutoConfiguration.class))
          .withBean(
              AwsCredentialsProvider.class,
              () ->
                  StaticCredentialsProvider.create(
                      AwsBasicCredentials.create(
                          LOCALSTACK.getAccessKey(), LOCALSTACK.getSecretKey())))
          .withPropertyValues(
              "aws.spring.region=" + LOCALSTACK.getRegion(),
              "aws.spring.endpoint=" + LOCALSTACK.getEndpoint());

  private static SqsMessageService serviceFor(SqsClient client, String queueUrl) {
    return new SqsMessageService(client, queueUrl);
  }

  @Test
  void standardQueueSendReceiveDeleteAndPerMessageDelay() {
    contextRunner.run(context -> {
      SqsClient client = context.getBean(SqsClient.class);
      String queueUrl =
          client
              .createQueue(CreateQueueRequest.builder().queueName("it-standard").build())
              .queueUrl();
      SqsMessageService service = serviceFor(client, queueUrl);

      service.send("hello");
      List<Message> received = service.receive(1, Duration.ofSeconds(5));
      assertThat(received).hasSize(1);
      assertThat(received.get(0).body()).isEqualTo("hello");
      service.delete(received.get(0).receiptHandle());

      service.send("later", Duration.ofSeconds(2));
      assertThat(service.receive(1, null)).isEmpty();
      assertThat(service.receive(1, Duration.ofSeconds(10)))
          .extracting(Message::body)
          .containsExactly("later");
    });
  }

  @Test
  void fifoQueueUsesDefaultGroupAndRejectsPerMessageDelay() {
    contextRunner.run(context -> {
      SqsClient client = context.getBean(SqsClient.class);
      String queueUrl =
          client
              .createQueue(
                  CreateQueueRequest.builder()
                      .queueName("it-fifo.fifo")
                      .attributes(
                          Map.of(
                              QueueAttributeName.FIFO_QUEUE, "true",
                              QueueAttributeName.CONTENT_BASED_DEDUPLICATION, "true"))
                      .build())
              .queueUrl();
      SqsMessageService service = serviceFor(client, queueUrl);

      service.send("ordered");
      assertThat(service.receive(1, Duration.ofSeconds(5)))
          .extracting(Message::body)
          .containsExactly("ordered");
      assertThatThrownBy(() -> service.send("later", Duration.ofSeconds(1)))
          .isInstanceOf(IllegalArgumentException.class);
    });
  }
}
