package io.github.davidkhala.aws.spring.sns;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sns.model.PublishRequest;
import software.amazon.awssdk.services.sns.model.PublishResponse;

class SnsPublisherTest {

  private final SnsClient client = mock(SnsClient.class);

  @Test
  void publishesToDefaultTopicWithSubject() {
    when(client.publish(any(PublishRequest.class)))
        .thenReturn(PublishResponse.builder().messageId("m1").build());

    PublishResponse response =
        new SnsPublisher(client, "arn:aws:sns:us-east-1:1:t").publish("hi", "Notice");

    assertThat(response.messageId()).isEqualTo("m1");
    ArgumentCaptor<PublishRequest> captor = ArgumentCaptor.forClass(PublishRequest.class);
    verify(client).publish(captor.capture());
    assertThat(captor.getValue().topicArn()).isEqualTo("arn:aws:sns:us-east-1:1:t");
    assertThat(captor.getValue().message()).isEqualTo("hi");
    assertThat(captor.getValue().subject()).isEqualTo("Notice");
  }

  @Test
  void failsWhenTopicArnIsNotConfigured() {
    SnsPublisher publisher = new SnsPublisher(client, "");
    assertThat(publisher.isConfigured()).isFalse();
    assertThatThrownBy(() -> publisher.publish("hi")).isInstanceOf(IllegalStateException.class);
  }
}
