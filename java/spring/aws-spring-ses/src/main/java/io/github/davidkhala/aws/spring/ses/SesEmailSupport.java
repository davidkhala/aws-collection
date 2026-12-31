package io.github.davidkhala.aws.spring.ses;

import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import software.amazon.awssdk.services.sesv2.model.SesV2Exception;

/**
 * Stateless helper functions for Amazon SES PII address redaction, recipient parsing, and safe
 * diagnostic truncation.
 */
public final class SesEmailSupport {

  /** Deliberately broad: over-matches rather than letting an email address leak into logs. */
  private static final Pattern ADDRESS_PATTERN =
      Pattern.compile("[A-Za-z0-9._%+'-]+@[A-Za-z0-9.-]+");

  private SesEmailSupport() {}

  /**
   * Replaces anything address-shaped in third-party diagnostic text with {@code <address
   * redacted>}.
   *
   * @param text diagnostic text, may be null
   * @return redacted text, or null when {@code text} is null
   */
  public static String redactAddresses(String text) {
    return text == null ? null : ADDRESS_PATTERN.matcher(text).replaceAll("<address redacted>");
  }

  /**
   * Splits a comma-separated address list, trimming entries and dropping blanks.
   *
   * @param raw comma-separated addresses, may be null
   * @return immutable list of addresses
   */
  public static List<String> splitAddresses(String raw) {
    if (raw == null || raw.isBlank()) {
      return List.of();
    }
    return Arrays.stream(raw.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
  }

  /**
   * Bounds diagnostic text to {@code maxLength} characters, appending a truncation marker if cut.
   *
   * @param text text to bound, may be null
   * @param maxLength maximum number of characters kept (must be non-negative)
   * @return bounded text, or null when {@code text} is null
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
   * Extracts the HTTP status code when {@code error} is a {@link SesV2Exception}.
   *
   * @param error any throwable
   * @return the HTTP status code, or null if {@code error} is not a {@link SesV2Exception}
   */
  public static Integer httpStatusCode(Throwable error) {
    return (error instanceof SesV2Exception se) ? se.statusCode() : null;
  }
}
