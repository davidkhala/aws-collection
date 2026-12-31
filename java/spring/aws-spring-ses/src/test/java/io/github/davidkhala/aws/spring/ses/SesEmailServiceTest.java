package io.github.davidkhala.aws.spring.ses;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.services.sesv2.SesV2Client;
import software.amazon.awssdk.services.sesv2.model.SendEmailRequest;
import software.amazon.awssdk.services.sesv2.model.SendEmailResponse;
import software.amazon.awssdk.services.sesv2.model.SesV2Exception;

class SesEmailServiceTest {

  @Test
  void sendsHtmlEmailVerbatimWithConfigurationSet() {
    SesV2Client ses = mock(SesV2Client.class);
    when(ses.sendEmail(any(SendEmailRequest.class)))
        .thenReturn(SendEmailResponse.builder().messageId("msg-1").build());

    SesEmailService service = new SesEmailService(ses, "noreply@example.com", "default-cfg");

    SendEmailResponse resp =
        service.send(
            SesEmailRequest.html(
                List.of(" user1@example.com "),
                List.of("cc@example.com"),
                List.of("bcc@example.com"),
                "Cutoff reminder",
                "<p>Hello</p>"));

    assertThat(resp.messageId()).isEqualTo("msg-1");
    ArgumentCaptor<SendEmailRequest> captor = ArgumentCaptor.forClass(SendEmailRequest.class);
    verify(ses).sendEmail(captor.capture());

    SendEmailRequest req = captor.getValue();
    assertThat(req.fromEmailAddress()).isEqualTo("noreply@example.com");
    assertThat(req.destination().toAddresses()).containsExactly("user1@example.com");
    assertThat(req.destination().ccAddresses()).containsExactly("cc@example.com");
    assertThat(req.destination().bccAddresses()).containsExactly("bcc@example.com");
    assertThat(req.content().simple().subject().data()).isEqualTo("Cutoff reminder");
    assertThat(req.content().simple().subject().charset()).isEqualTo("UTF-8");
    assertThat(req.content().simple().body().html().data()).isEqualTo("<p>Hello</p>");
    assertThat(req.configurationSetName()).isEqualTo("default-cfg");
  }

  @Test
  void sendsTextEmailWithPerRequestOverrides() {
    SesV2Client ses = mock(SesV2Client.class);
    when(ses.sendEmail(any(SendEmailRequest.class)))
        .thenReturn(SendEmailResponse.builder().messageId("msg-2").build());

    SesEmailService service = new SesEmailService(ses, "default@example.com", "cfg-a");
    service.send(
        SesEmailRequest.builder()
            .to(List.of("to@example.com"))
            .subject("Plain")
            .textBody("plain body")
            .fromAddress("override@example.com")
            .configurationSet("cfg-b")
            .build());

    ArgumentCaptor<SendEmailRequest> captor = ArgumentCaptor.forClass(SendEmailRequest.class);
    verify(ses).sendEmail(captor.capture());
    SendEmailRequest req = captor.getValue();
    assertThat(req.fromEmailAddress()).isEqualTo("override@example.com");
    assertThat(req.configurationSetName()).isEqualTo("cfg-b");
    assertThat(req.content().simple().body().text().data()).isEqualTo("plain body");
    assertThat(req.content().simple().body().html()).isNull();
  }

  @Test
  void failsClosedWhenFromAddressBlankOrRecipientsEmpty() {
    SesV2Client ses = mock(SesV2Client.class);
    SesEmailService unconfigured = new SesEmailService(ses, "   ", "");
    assertThat(unconfigured.isConfigured()).isFalse();
    assertThatThrownBy(
            () -> unconfigured.send(SesEmailRequest.html(List.of("a@b.com"), "Subj", "<p/>")))
        .isInstanceOf(IllegalStateException.class);

    SesEmailService configured = new SesEmailService(ses, "from@example.com", "");
    assertThat(configured.isConfigured()).isTrue();
    assertThatThrownBy(
            () -> configured.send(SesEmailRequest.html(List.of(" ", ""), "Subj", "<p/>")))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void sendRawSendsMimeVerbatim() {
    SesV2Client ses = mock(SesV2Client.class);
    when(ses.sendEmail(any(SendEmailRequest.class)))
        .thenReturn(SendEmailResponse.builder().messageId("raw-1").build());

    byte[] rawMime = new byte[] {'S', 'u', 'b', 'j', ':', '\r', '\n', 0x00, (byte) 0xFF};
    SesEmailService service = new SesEmailService(ses, "noreply@example.com", "cfg");
    service.sendRaw(rawMime);

    ArgumentCaptor<SendEmailRequest> captor = ArgumentCaptor.forClass(SendEmailRequest.class);
    verify(ses).sendEmail(captor.capture());
    SendEmailRequest req = captor.getValue();
    assertThat(req.content().raw().data().asByteArray()).isEqualTo(rawMime);
    assertThat(req.fromEmailAddress()).isEqualTo("noreply@example.com");
    assertThat(req.configurationSetName()).isEqualTo("cfg");

    assertThatThrownBy(() -> service.sendRaw(new byte[0]))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void supportHelpersWorkAsExpected() {
    assertThat(SesEmailSupport.redactAddresses(null)).isNull();
    assertThat(SesEmailSupport.redactAddresses("to a.b+tag@x.invalid and o'brien@y.invalid"))
        .isEqualTo("to <address redacted> and <address redacted>");

    assertThat(SesEmailSupport.splitAddresses(" a@x.com , , b@y.com "))
        .containsExactly("a@x.com", "b@y.com");
    assertThat(SesEmailSupport.splitAddresses("   ")).isEmpty();

    assertThat(SesEmailSupport.truncate("short", 10)).isEqualTo("short");
    assertThat(SesEmailSupport.truncate("abcdef", 3)).isEqualTo("abc…[truncated]");
    assertThat(SesEmailSupport.truncate(null, 5)).isNull();

    assertThat(
            SesEmailSupport.httpStatusCode(
                SesV2Exception.builder().statusCode(400).message("bad").build()))
        .isEqualTo(400);
    assertThat(SesEmailSupport.httpStatusCode(new RuntimeException("boom"))).isNull();
  }
}
