package io.github.davidkhala.aws.spring.ses.testing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.davidkhala.aws.spring.ses.SesEmailRequest;
import io.github.davidkhala.aws.spring.ses.SesEmailService;
import java.util.List;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.sesv2.model.SendEmailResponse;
import software.amazon.awssdk.services.sesv2.model.SesV2Exception;

class InMemorySesV2ClientTest {

  @Test
  void recordsSentRequestsAndSupportsFailureInjection() {
    InMemorySesV2Client client = new InMemorySesV2Client();
    SesEmailService service =
        new SesEmailService(client, "noreply@example.com", "default-cfg", "[SQCC]");

    SendEmailResponse r1 =
        service.send(SesEmailRequest.html(List.of("u@example.com"), "Notice", "<p>Hi</p>"));
    assertThat(r1.messageId()).isEqualTo("in-memory-msg-1");
    assertThat(client.sentRequests()).hasSize(1);
    assertThat(client.lastRequest()).isPresent();
    assertThat(client.lastRequest().get().content().simple().subject().data())
        .isEqualTo("[SQCC]Notice");

    client.setNextFailure(SesV2Exception.builder().statusCode(400).message("bad").build());
    assertThatThrownBy(() -> service.send(SesEmailRequest.text(List.of("u@example.com"), "S", "B")))
        .isInstanceOf(SesV2Exception.class);

    client.clear();
    assertThat(client.sentRequests()).isEmpty();
    assertThat(client.lastRequest()).isEmpty();
  }
}
