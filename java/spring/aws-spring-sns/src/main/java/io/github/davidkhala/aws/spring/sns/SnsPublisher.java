package io.github.davidkhala.aws.spring.sns;

import java.util.Objects;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sns.model.PublishRequest;
import software.amazon.awssdk.services.sns.model.PublishResponse;

/** Stateless Amazon SNS publisher bound to a default topic ARN. */
public class SnsPublisher {

  private final SnsClient snsClient;
  private final String defaultTopicArn;

  /**
   * Creates a publisher with an explicit default topic ARN.
   *
   * @param snsClient configured AWS SDK v2 SNS client
   * @param defaultTopicArn default topic ARN
   */
  public SnsPublisher(SnsClient snsClient, String defaultTopicArn) {
    this.snsClient = Objects.requireNonNull(snsClient, "snsClient must not be null");
    this.defaultTopicArn = defaultTopicArn == null ? "" : defaultTopicArn.trim();
  }

  /**
   * Returns whether a default topic ARN is configured.
   *
   * @return {@code true} when a non-blank default topic ARN is configured
   */
  public boolean isConfigured() {
    return !defaultTopicArn.isBlank();
  }

  /**
   * Publishes a message to the default topic.
   *
   * @param message the message body
   * @return the SNS response
   */
  public PublishResponse publish(String message) {
    return publish(message, null);
  }

  /**
   * Publishes a message with an optional subject to the default topic.
   *
   * @param message the message body
   * @param subject optional subject (used by email subscriptions); {@code null} to omit
   * @return the SNS response
   */
  public PublishResponse publish(String message, String subject) {
    Objects.requireNonNull(message, "message must not be null");
    if (defaultTopicArn.isBlank()) {
      throw new IllegalStateException("AWS SNS topic-arn is not configured");
    }

    PublishRequest.Builder request =
        PublishRequest.builder().topicArn(defaultTopicArn).message(message);
    if (subject != null && !subject.isBlank()) {
      request.subject(subject);
    }
    return snsClient.publish(request.build());
  }
}
