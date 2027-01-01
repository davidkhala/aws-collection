package io.github.davidkhala.aws.spring.sqs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.DeleteMessageRequest;
import software.amazon.awssdk.services.sqs.model.Message;
import software.amazon.awssdk.services.sqs.model.ReceiveMessageRequest;
import software.amazon.awssdk.services.sqs.model.ReceiveMessageResponse;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;
import software.amazon.awssdk.services.sqs.model.SendMessageResponse;

class SqsMessageServiceTest {

  private static final String STANDARD = "https://sqs.us-east-1.amazonaws.com/1/q";
  private static final String FIFO = "https://sqs.us-east-1.amazonaws.com/1/q.fifo";

  private final SqsClient client = mock(SqsClient.class);

  @Test
  void sendsToStandardQueueWithPerMessageDelay() {
    when(client.sendMessage(any(SendMessageRequest.class)))
        .thenReturn(SendMessageResponse.builder().messageId("m1").build());

    new SqsMessageService(client, STANDARD).send("hi", Duration.ofSeconds(5));

    ArgumentCaptor<SendMessageRequest> captor = ArgumentCaptor.forClass(SendMessageRequest.class);
    verify(client).sendMessage(captor.capture());
    assertThat(captor.getValue().queueUrl()).isEqualTo(STANDARD);
    assertThat(captor.getValue().messageBody()).isEqualTo("hi");
    assertThat(captor.getValue().delaySeconds()).isEqualTo(5);
    assertThat(captor.getValue().messageGroupId()).isNull();
  }

  @Test
  void sendsToFifoQueueWithDefaultGroupAndRejectsPerMessageDelay() {
    when(client.sendMessage(any(SendMessageRequest.class)))
        .thenReturn(SendMessageResponse.builder().messageId("m1").build());
    SqsMessageService service = new SqsMessageService(client, FIFO);

    service.send("hi");

    ArgumentCaptor<SendMessageRequest> captor = ArgumentCaptor.forClass(SendMessageRequest.class);
    verify(client).sendMessage(captor.capture());
    assertThat(captor.getValue().messageGroupId()).isEqualTo("default");
    assertThat(captor.getValue().delaySeconds()).isNull();
    assertThatThrownBy(() -> service.send("hi", Duration.ofSeconds(1)))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void receivesAndDeletes() {
    when(client.receiveMessage(any(ReceiveMessageRequest.class)))
        .thenReturn(
            ReceiveMessageResponse.builder()
                .messages(Message.builder().body("hi").receiptHandle("rh").build())
                .build());
    SqsMessageService service = new SqsMessageService(client, STANDARD);

    List<Message> messages = service.receive(5, Duration.ofSeconds(10));
    assertThat(messages).hasSize(1);

    ArgumentCaptor<ReceiveMessageRequest> captor =
        ArgumentCaptor.forClass(ReceiveMessageRequest.class);
    verify(client).receiveMessage(captor.capture());
    assertThat(captor.getValue().maxNumberOfMessages()).isEqualTo(5);
    assertThat(captor.getValue().waitTimeSeconds()).isEqualTo(10);

    service.delete("rh");
    ArgumentCaptor<DeleteMessageRequest> del = ArgumentCaptor.forClass(DeleteMessageRequest.class);
    verify(client).deleteMessage(del.capture());
    assertThat(del.getValue().receiptHandle()).isEqualTo("rh");
  }

  @Test
  void failsWhenQueueUrlIsNotConfigured() {
    SqsMessageService service = new SqsMessageService(client, "");
    assertThat(service.isConfigured()).isFalse();
    assertThatThrownBy(() -> service.send("hi")).isInstanceOf(IllegalStateException.class);
  }
}
