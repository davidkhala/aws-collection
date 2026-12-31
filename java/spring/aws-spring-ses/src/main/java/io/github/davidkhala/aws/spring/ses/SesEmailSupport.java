package io.github.davidkhala.aws.spring.ses;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import software.amazon.awssdk.services.sesv2.model.SesV2Exception;

/**
 * Stateless helper functions for Amazon SES subject prefixing, PII address redaction, recipient
 * parsing, and safe diagnostic truncation.
 */
public final class SesEmailSupport {

  /** Deliberately broad: over-matches rather than letting an email address leak into logs. */
  private static final Pattern ADDRESS_PATTERN =
      Pattern.compile("[A-Za-z0-9._%+'-]+@[A-Za-z0-9.-]+");

  private static final Pattern RAW_SUBJECT_LINE = Pattern.compile("(?im)^Subject:[ \\t]*(.*)$");

  private SesEmailSupport() {}

  /**
   * Prepends {@code prefix} verbatim to {@code subject} if non-empty and not already present
   * (idempotent).
   */
  public static String applySubjectPrefix(String subject, String prefix) {
    String base = subject != null ? subject : "";
    if (prefix == null || prefix.isEmpty() || base.startsWith(prefix)) {
      return base;
    }
    return prefix + base;
  }

  /**
   * Applies {@link #applySubjectPrefix(String, String)} to the {@code Subject:} header of a raw
   * MIME message while preserving original line endings and leaving binary/body bytes untouched.
   */
  public static byte[] applyRawMimeSubjectPrefix(byte[] rawMime, String prefix) {
    if (rawMime == null || rawMime.length == 0 || prefix == null || prefix.isEmpty()) {
      return rawMime;
    }

    int headerEnd = findHeaderEnd(rawMime);
    byte[] headerBytes = Arrays.copyOfRange(rawMime, 0, headerEnd);
    String headerText = new String(headerBytes, StandardCharsets.ISO_8859_1);

    Matcher matcher = RAW_SUBJECT_LINE.matcher(headerText);
    if (!matcher.find()) {
      return rawMime;
    }

    String rawValue = matcher.group(1);
    boolean hasCarriageReturn = rawValue.endsWith("\r");
    String cleanIsoValue =
        hasCarriageReturn ? rawValue.substring(0, rawValue.length() - 1) : rawValue;
    String decodedSubject =
        new String(cleanIsoValue.getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8);
    String updatedSubject = applySubjectPrefix(decodedSubject, prefix);
    if (updatedSubject.equals(decodedSubject)) {
      return rawMime;
    }

    String replacement =
        "Subject: "
            + new String(
                updatedSubject.getBytes(StandardCharsets.UTF_8), StandardCharsets.ISO_8859_1)
            + (hasCarriageReturn ? "\r" : "");
    String updatedHeader =
        headerText.substring(0, matcher.start())
            + replacement
            + headerText.substring(matcher.end());

    byte[] updatedHeaderBytes = updatedHeader.getBytes(StandardCharsets.ISO_8859_1);
    byte[] out = new byte[updatedHeaderBytes.length + (rawMime.length - headerEnd)];
    System.arraycopy(updatedHeaderBytes, 0, out, 0, updatedHeaderBytes.length);
    System.arraycopy(
        rawMime, headerEnd, out, updatedHeaderBytes.length, rawMime.length - headerEnd);
    return out;
  }

  /**
   * Replaces anything address-shaped in third-party diagnostic text with {@code <address
   * redacted>}.
   */
  public static String redactAddresses(String text) {
    return text == null ? null : ADDRESS_PATTERN.matcher(text).replaceAll("<address redacted>");
  }

  /** Splits a comma-separated address list, trimming entries and dropping blanks. */
  public static List<String> splitAddresses(String raw) {
    if (raw == null || raw.isBlank()) {
      return List.of();
    }
    return Arrays.stream(raw.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
  }

  /**
   * Bounds diagnostic text to {@code maxLength} characters, appending {@code …[truncated]} if cut.
   */
  public static String truncate(String text, int maxLength) {
    if (maxLength < 0) {
      throw new IllegalArgumentException("maxLength must be >= 0");
    }
    if (text == null || text.length() <= maxLength) {
      return text;
    }
    return text.substring(0, maxLength) + "…[truncated]";
  }

  /**
   * Extracts the HTTP status code when {@code error} is a {@link SesV2Exception}, or {@code null}.
   */
  public static Integer httpStatusCode(Throwable error) {
    return (error instanceof SesV2Exception se) ? se.statusCode() : null;
  }

  private static int findHeaderEnd(byte[] raw) {
    for (int i = 0; i < raw.length - 1; i++) {
      if (i + 3 < raw.length
          && raw[i] == '\r'
          && raw[i + 1] == '\n'
          && raw[i + 2] == '\r'
          && raw[i + 3] == '\n') {
        return i + 4;
      }
      if (raw[i] == '\n' && raw[i + 1] == '\n') {
        return i + 2;
      }
    }
    return raw.length;
  }
}
