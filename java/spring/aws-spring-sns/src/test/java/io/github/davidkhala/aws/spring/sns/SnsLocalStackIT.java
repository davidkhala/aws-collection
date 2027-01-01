package io.github.davidkhala.aws.spring.sns;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.davidkhala.aws.spring.core.AwsCoreAutoConfiguration;
import io.github.davidkhala.aws.spring.sqs.SqsAutoConfiguration;
import io.github.davidkhala.aws.spring.sqs.SqsMessageService;
import java.time.Duration;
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
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sns.model.SubscribeRequest;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.CreateQueueRequest;
import software.amazon.awssdk.services.sqs.model.GetQueueAttributesRequest;
import software.amazon.awssdk.services.sqs.model.Message;
import software.amazon.awssdk.services.sqs.model.QueueAttributeName;

@Tag("integration")
@Testcontainers(disabledWithoutDocker = true)
@EnabledIfEnvironmentVariable(named = "LOCALSTACK_AUTH_TOKEN", matches = ".+")
class SnsLocalStackIT {

  @Container
  static final LocalStackContainer LOCALSTACK =
      new LocalStackContainer(DockerImageName.parse("localstack/localstack:latest"))
          .withEnv(
              "LOCALSTACK_AUTH_TOKEN", System.getenv().getOrDefault("LOCALSTACK_AUTH_TOKEN", ""));

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner()
          .withConfiguration(
              AutoConfigurations.of(
                  AwsCoreAutoConfiguration.class,
                  SnsAutoConfiguration.class,
                  SqsAutoConfiguration.class))
          .withBean(
              AwsCredentialsProvider.class,
              () ->
                  StaticCredentialsProvider.create(
                      AwsBasicCredentials.create(
                          LOCALSTACK.getAccessKey(), LOCALSTACK.getSecretKey())))
          .withPropertyValues(
              "aws.spring.region=" + LOCALSTACK.getRegion(),
              "aws.spring.endpoint=" + LOCALSTACK.getEndpoint());

  @Test
  void publishedMessageFansOutToSubscribedSqsQueue() {
    contextRunner.run(context -> {
      SnsClient sns = context.getBean(SnsClient.class);
      SqsClient sqs = context.getBean(SqsClient.class);

      String topicArn = sns.createTopic(r -> r.name("it-topic")).topicArn();
      String queueUrl =
          sqs.createQueue(CreateQueueRequest.builder().queueName("it-sub").build()).queueUrl();
      String queueArn =
          sqs.getQueueAttributes(
                  GetQueueAttributesRequest.builder()
                      .queueUrl(queueUrl)
                      .attributeNames(QueueAttributeName.QUEUE_ARN)
                      .build())
              .attributes()
              .get(QueueAttributeName.QUEUE_ARN);
      sns.subscribe(
          SubscribeRequest.builder()
              .topicArn(topicArn)
              .protocol("sqs")
              .endpoint(queueArn)
              .attributes(Map.of("RawMessageDelivery", "true"))
              .build());

      SnsPublisher publisher = new SnsPublisher(sns, topicArn);
      assertThat(publisher.publish("hello", "Notice").messageId()).isNotBlank();

      Message received =
          new SqsMessageService(sqs, queueUrl).receive(1, Duration.ofSeconds(10)).get(0);
      assertThat(received.body()).isEqualTo("hello");
    });
  }
}
