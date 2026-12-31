package io.github.davidkhala.aws.spring.ses;

import java.util.List;

/**
 * Immutable request for sending an email via {@link SesEmailService}.
 *
 * @param to primary recipient email addresses
 * @param cc carbon-copy recipient email addresses
 * @param bcc blind-carbon-copy recipient email addresses
 * @param subject email subject (prefixing is applied centrally by {@link SesEmailService})
 * @param htmlBody optional HTML body content
 * @param textBody optional plain-text body content
 * @param fromAddress optional per-request sender override (falls back to configured default)
 * @param configurationSet optional per-request SES configuration set override
 */
public record SesEmailRequest(
    List<String> to,
    List<String> cc,
    List<String> bcc,
    String subject,
    String htmlBody,
    String textBody,
    String fromAddress,
    String configurationSet) {

  public SesEmailRequest {
    to = normalizeAddresses(to);
    cc = normalizeAddresses(cc);
    bcc = normalizeAddresses(bcc);
    subject = subject == null ? "" : subject;
    fromAddress = fromAddress == null ? "" : fromAddress.trim();
    configurationSet = configurationSet == null ? "" : configurationSet.trim();
  }

  /** Creates an HTML email request with primary recipients only. */
  public static SesEmailRequest html(List<String> to, String subject, String htmlBody) {
    return new SesEmailRequest(to, List.of(), List.of(), subject, htmlBody, null, null, null);
  }

  /** Creates an HTML email request with {@code to}, {@code cc}, and {@code bcc} recipients. */
  public static SesEmailRequest html(
      List<String> to, List<String> cc, List<String> bcc, String subject, String htmlBody) {
    return new SesEmailRequest(to, cc, bcc, subject, htmlBody, null, null, null);
  }

  /** Creates a plain-text email request with primary recipients only. */
  public static SesEmailRequest text(List<String> to, String subject, String textBody) {
    return new SesEmailRequest(to, List.of(), List.of(), subject, null, textBody, null, null);
  }

  /** Returns a fluent {@link Builder} for constructing a {@link SesEmailRequest}. */
  public static Builder builder() {
    return new Builder();
  }

  private static List<String> normalizeAddresses(List<String> addresses) {
    if (addresses == null || addresses.isEmpty()) {
      return List.of();
    }
    return addresses.stream().filter(a -> a != null && !a.isBlank()).map(String::trim).toList();
  }

  /** Fluent builder for {@link SesEmailRequest}. */
  public static final class Builder {
    private List<String> to = List.of();
    private List<String> cc = List.of();
    private List<String> bcc = List.of();
    private String subject = "";
    private String htmlBody;
    private String textBody;
    private String fromAddress;
    private String configurationSet;

    private Builder() {}

    public Builder to(List<String> to) {
      this.to = to;
      return this;
    }

    public Builder cc(List<String> cc) {
      this.cc = cc;
      return this;
    }

    public Builder bcc(List<String> bcc) {
      this.bcc = bcc;
      return this;
    }

    public Builder subject(String subject) {
      this.subject = subject;
      return this;
    }

    public Builder htmlBody(String htmlBody) {
      this.htmlBody = htmlBody;
      return this;
    }

    public Builder textBody(String textBody) {
      this.textBody = textBody;
      return this;
    }

    public Builder fromAddress(String fromAddress) {
      this.fromAddress = fromAddress;
      return this;
    }

    public Builder configurationSet(String configurationSet) {
      this.configurationSet = configurationSet;
      return this;
    }

    public SesEmailRequest build() {
      return new SesEmailRequest(
          to, cc, bcc, subject, htmlBody, textBody, fromAddress, configurationSet);
    }
  }
}
