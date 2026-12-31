package io.github.davidkhala.aws.spring.ses;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Environment-agnostic configuration properties for Amazon SES v2 email delivery.
 *
 * @param enabled whether SES auto-configuration is enabled (defaults to {@code true})
 * @param region optional SES-specific AWS region override
 * @param endpoint optional SES endpoint override URL
 * @param fromAddress default verified sender email address
 * @param configurationSet optional default SES configuration set name
 * @param subjectPrefix optional non-production subject prefix (preserved verbatim, never trimmed)
 * @param apiCallTimeout optional SES-specific total API call timeout
 * @param apiCallAttemptTimeout optional SES-specific single-attempt timeout
 */
@ConfigurationProperties(prefix = "aws.spring.ses")
public record SesProperties(
    Boolean enabled,
    String region,
    String endpoint,
    String fromAddress,
    String configurationSet,
    String subjectPrefix,
    Duration apiCallTimeout,
    Duration apiCallAttemptTimeout) {

  public SesProperties {
    enabled = enabled == null ? Boolean.TRUE : enabled;
    region = region == null ? "" : region.trim();
    endpoint = endpoint == null ? "" : endpoint.trim();
    fromAddress = fromAddress == null ? "" : fromAddress.trim();
    configurationSet = configurationSet == null ? "" : configurationSet.trim();
    subjectPrefix = subjectPrefix == null ? "" : subjectPrefix;
  }
}
