package io.github.davidkhala.aws.spring.ses;

import java.util.Objects;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.sesv2.SesV2Client;
import software.amazon.awssdk.services.sesv2.model.Body;
import software.amazon.awssdk.services.sesv2.model.Content;
import software.amazon.awssdk.services.sesv2.model.Destination;
import software.amazon.awssdk.services.sesv2.model.EmailContent;
import software.amazon.awssdk.services.sesv2.model.Message;
import software.amazon.awssdk.services.sesv2.model.RawMessage;
import software.amazon.awssdk.services.sesv2.model.SendEmailRequest;
import software.amazon.awssdk.services.sesv2.model.SendEmailResponse;

/**
 * Stateless Amazon SES v2 email sender enforcing centralized subject prefixing across both simple
 * and raw MIME messages.
 */
public class SesEmailService {

  private final SesV2Client sesClient;
  private final String defaultFromAddress;
  private final String defaultConfigurationSet;
  private final String subjectPrefix;

  /** Creates a service from a {@link SesV2Client} and {@link SesProperties}. */
  public SesEmailService(SesV2Client sesClient, SesProperties properties) {
    this(
        sesClient,
        properties.fromAddress(),
        properties.configurationSet(),
        properties.subjectPrefix());
  }

  /**
   * Creates a service with explicit default sender, configuration set, and subject prefix.
   *
   * @param sesClient configured AWS SDK v2 SES v2 client
   * @param defaultFromAddress default verified sender address
   * @param defaultConfigurationSet optional default SES configuration set
   * @param subjectPrefix optional non-production subject prefix (applied verbatim, never trimmed)
   */
  public SesEmailService(
      SesV2Client sesClient,
      String defaultFromAddress,
      String defaultConfigurationSet,
      String subjectPrefix) {
    this.sesClient = Objects.requireNonNull(sesClient, "sesClient must not be null");
    this.defaultFromAddress = defaultFromAddress == null ? "" : defaultFromAddress.trim();
    this.defaultConfigurationSet =
        defaultConfigurationSet == null ? "" : defaultConfigurationSet.trim();
    this.subjectPrefix = subjectPrefix == null ? "" : subjectPrefix;
  }

  /** Returns {@code true} when a non-blank default sender address is configured. */
  public boolean isConfigured() {
    return !defaultFromAddress.isBlank();
  }

  /** Sends a simple HTML and/or plain-text email via AWS SES v2. */
  public SendEmailResponse send(SesEmailRequest request) {
    Objects.requireNonNull(request, "request must not be null");

    String from = request.fromAddress().isBlank() ? defaultFromAddress : request.fromAddress();
    if (from.isBlank()) {
      throw new IllegalStateException("AWS SES from-address is not configured");
    }
    if (request.to().isEmpty()) {
      throw new IllegalArgumentException("No recipient addresses");
    }

    Destination.Builder destBuilder = Destination.builder().toAddresses(request.to());
    if (!request.cc().isEmpty()) {
      destBuilder.ccAddresses(request.cc());
    }
    if (!request.bcc().isEmpty()) {
      destBuilder.bccAddresses(request.bcc());
    }

    Body.Builder bodyBuilder = Body.builder();
    if (request.htmlBody() != null) {
      bodyBuilder.html(Content.builder().charset("UTF-8").data(request.htmlBody()).build());
    }
    if (request.textBody() != null) {
      bodyBuilder.text(Content.builder().charset("UTF-8").data(request.textBody()).build());
    }
    if (request.htmlBody() == null && request.textBody() == null) {
      bodyBuilder.html(Content.builder().charset("UTF-8").data("").build());
    }

    Message message =
        Message.builder()
            .subject(
                Content.builder()
                    .charset("UTF-8")
                    .data(SesEmailSupport.applySubjectPrefix(request.subject(), subjectPrefix))
                    .build())
            .body(bodyBuilder.build())
            .build();

    SendEmailRequest.Builder reqBuilder =
        SendEmailRequest.builder()
            .fromEmailAddress(from)
            .destination(destBuilder.build())
            .content(EmailContent.builder().simple(message).build());

    String configSet =
        request.configurationSet().isBlank() ? defaultConfigurationSet : request.configurationSet();
    if (!configSet.isBlank()) {
      reqBuilder.configurationSetName(configSet);
    }

    return sesClient.sendEmail(reqBuilder.build());
  }

  /**
   * Sends a raw MIME email via AWS SES v2, applying the configured {@code subjectPrefix} to its
   * {@code Subject:} header if present.
   */
  public SendEmailResponse sendRaw(byte[] rawMimeBytes) {
    if (rawMimeBytes == null || rawMimeBytes.length == 0) {
      throw new IllegalArgumentException("rawMimeBytes must not be empty");
    }
    byte[] prefixed = SesEmailSupport.applyRawMimeSubjectPrefix(rawMimeBytes, subjectPrefix);

    SendEmailRequest.Builder reqBuilder =
        SendEmailRequest.builder()
            .content(
                EmailContent.builder()
                    .raw(RawMessage.builder().data(SdkBytes.fromByteArray(prefixed)).build())
                    .build());

    if (!defaultFromAddress.isBlank()) {
      reqBuilder.fromEmailAddress(defaultFromAddress);
    }
    if (!defaultConfigurationSet.isBlank()) {
      reqBuilder.configurationSetName(defaultConfigurationSet);
    }

    return sesClient.sendEmail(reqBuilder.build());
  }
}
