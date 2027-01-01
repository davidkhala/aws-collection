package io.github.davidkhala.aws.spring.sqs;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.DeleteMessageRequest;
import software.amazon.awssdk.services.sqs.model.Message;
import software.amazon.awssdk.services.sqs.model.ReceiveMessageRequest;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;
import software.amazon.awssdk.services.sqs.model.SendMessageResponse;

/** Stateless Amazon SQS sender/receiver bound to a default queue URL. */
public class SqsMessageService {

  private static final String DEFAULT_MESSAGE_GROUP_ID = "default";

  private final SqsClient sqsClient;
  private final String defaultQueueUrl;

  /**
   * Creates a service with an explicit default queue URL.
   *
   * @param sqsClient configured AWS SDK v2 SQS client
   * @param defaultQueueUrl default queue URL
   */
  public SqsMessageService(SqsClient sqsClient, String defaultQueueUrl) {
    this.sqsClient = Objects.requireNonNull(sqsClient, "sqsClient must not be null");
    this.defaultQueueUrl = defaultQueueUrl == null ? "" : defaultQueueUrl.trim();
  }

  /**
   * Returns whether a default queue URL is configured.
   *
   * @return {@code true} when a non-blank default queue URL is configured
   */
  public boolean isConfigured() {
    return !defaultQueueUrl.isBlank();
  }

  /**
   * Sends a message to the default queue, inheriting the queue's delivery delay. FIFO queues (URL
   * ending in {@code .fifo}) use message group {@code default}.
   *
   * @param body the message body
   * @return the SQS response
   */
  public SendMessageResponse send(String body) {
    return send(body, null);
  }

  /**
   * Sends a message to the default queue with a per-message delay (standard queues only).
   *
   * @param body the message body
   * @param delay message timer (0-15 minutes); {@code null} inherits the queue delay
   * @return the SQS response
   */
  public SendMessageResponse send(String body, Duration delay) {
    Objects.requireNonNull(body, "body must not be null");
    String queueUrl = requireQueueUrl();

    SendMessageRequest.Builder request =
        SendMessageRequest.builder().queueUrl(queueUrl).messageBody(body);
    if (isFifo(queueUrl)) {
      if (delay != null) {
        throw new IllegalArgumentException("FIFO queues only support queue-level delays");
      }
      request.messageGroupId(DEFAULT_MESSAGE_GROUP_ID);
    } else if (delay != null) {
      request.delaySeconds((int) delay.toSeconds());
    }
    return sqsClient.sendMessage(request.build());
  }

  /**
   * Receives messages from the default queue.
   *
   * @param maxMessages maximum number of messages (1-10)
   * @param waitTime long-polling wait time (0-20 seconds); {@code null} for short polling
   * @return the received messages, possibly empty
   */
  public List<Message> receive(int maxMessages, Duration waitTime) {
    ReceiveMessageRequest.Builder request =
        ReceiveMessageRequest.builder()
            .queueUrl(requireQueueUrl())
            .maxNumberOfMessages(maxMessages);
    if (waitTime != null) {
      request.waitTimeSeconds((int) waitTime.toSeconds());
    }
    return sqsClient.receiveMessage(request.build()).messages();
  }

  /**
   * Deletes a received message from the default queue.
   *
   * @param receiptHandle the receipt handle returned by {@link #receive}
   */
  public void delete(String receiptHandle) {
    Objects.requireNonNull(receiptHandle, "receiptHandle must not be null");
    sqsClient.deleteMessage(
        DeleteMessageRequest.builder()
            .queueUrl(requireQueueUrl())
            .receiptHandle(receiptHandle)
            .build());
  }

  private String requireQueueUrl() {
    if (defaultQueueUrl.isBlank()) {
      throw new IllegalStateException("AWS SQS queue-url is not configured");
    }
    return defaultQueueUrl;
  }

  private static boolean isFifo(String queueUrl) {
    return queueUrl.endsWith(".fifo");
  }
}
