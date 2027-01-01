# aws-spring (`io.github.davidkhala:aws-spring-*`)

Lightweight Spring Boot 4 / Java 25 auto-configuration starters wrapping the official **AWS SDK for Java v2** directly (without `io.awspring.cloud` and excluding `netty-nio-client` for synchronous clients).

## Modules

| Artifact | Description |
|---|---|
| `io.github.davidkhala:aws-spring-core` | Shared `aws.spring.*` properties, `DefaultCredentialsProvider` (`sts` on runtime classpath for EKS Pod Identity / IRSA), and client builder helpers |
| `io.github.davidkhala:aws-spring-s3` | `S3Client` (`S3ClientBuilderCustomizer`) + `S3StorageFactory` auto-configuration and bucket-bound `S3StorageService` (`aws.spring.s3.*`, conditional puts, 403-as-absent option) |
| `io.github.davidkhala:aws-spring-ses` | `SesV2Client` (`SesV2ClientBuilderCustomizer`) + `SesEmailService` auto-configuration, simple + raw MIME sending, and generic `SesEmailSupport` helpers (`aws.spring.ses.*`) |
| `io.github.davidkhala:aws-spring-sns` | `SnsClient` (`SnsClientBuilderCustomizer`) + `SnsPublisher` auto-configuration, publishing to a default topic (`aws.spring.sns.*`) |
| `io.github.davidkhala:aws-spring-sqs` | `SqsClient` (`SqsClientBuilderCustomizer`) + `SqsMessageService` auto-configuration, send (with per-message delay) / receive / delete on a default queue, FIFO-aware (`aws.spring.sqs.*`) |

### Multi-Bucket `S3StorageFactory` & `S3StorageService` API

`S3AutoConfiguration` registers a shared `S3Client` and `S3StorageFactory`. Each domain service injects `S3StorageFactory` and binds its own bucket (zero repeated client/KMS config, no `@Qualifier` needed):

```java
@Service
public class ReportStorage {
  private final S3StorageService s3;

  public ReportStorage(S3StorageFactory factory, @Value("${app.reports.bucket}") String bucket) {
    this.s3 = factory.forBucket(bucket); // uses shared S3Client & default aws.spring.s3.kms-key-id
    // Or optional: factory.forBucketIfConfigured(bucket)
    // Or override KMS per bucket: factory.forBucketWithKms(bucket, customKmsKeyId)
  }
}
```

`S3StorageService` exposes operations bound to its constructor bucket:
- `bucket()`, `uri(key)`
- `uploadBytes(key, content, contentType)`, `uploadBytesIfAbsent(key, content, contentType)`
- `uploadStream(key, content, contentLength, contentType)`, `uploadStreamIfAbsent(key, content, contentLength, contentType)`
- `download(key)`, `downloadOrEmpty(key)`, `openStream(key)`
- `exists(key)`, `delete(key)`

### `SesEmailService` & `SesV2ClientBuilderCustomizer`

`SesAutoConfiguration` registers `SesV2Client` and `SesEmailService`. Applications can customize the client builder (for example, pinning a region in code) via a `SesV2ClientBuilderCustomizer` bean:

```java
@Bean
public SesV2ClientBuilderCustomizer sesRegionCustomizer() {
  return builder -> builder.region(Region.US_EAST_1);
}
```

### Configuration Properties

```yaml
aws:
  spring:
    region: ${AWS_REGION:} # Optional; omit to use AWS SDK DefaultAwsRegionProviderChain
    endpoint: ${AWS_ENDPOINT:} # Optional global endpoint override
    api-call-timeout: 30s
    api-call-attempt-timeout: 10s
    s3:
      enabled: true
      kms-key-id: ${AWS_S3_KMS_KEY_ID:}
      endpoint: ${AWS_S3_ENDPOINT:}
      path-style-access: ${AWS_S3_PATH_STYLE_ACCESS:false}
      treat-forbidden-as-absent: false
    ses:
      enabled: true
      from-address: ${AWS_SES_FROM_ADDRESS:}
      configuration-set: ${AWS_SES_CONFIGURATION_SET:}
    sns:
      enabled: true
      topic-arn: ${AWS_SNS_TOPIC_ARN:}
    sqs:
      enabled: true
      queue-url: ${AWS_SQS_QUEUE_URL:}
```

## Local Verification

```bash
./gradlew spotlessCheck test javadoc publishToMavenLocal
```

`test` needs no Docker. `integrationTest` runs the `@Tag("integration")` tests through Testcontainers (requires Docker or Podman; tests are skipped when no container runtime is available):

| Module | Emulator image | Notes |
|---|---|---|
| S3, SNS, SQS | `localstack/localstack:latest` | requires `LOCALSTACK_AUTH_TOKEN`; skipped when unset |
| SES v2 | `ghcr.io/domdomegg/aws-ses-v2-local:latest` ([aws-ses-v2-local](https://github.com/domdomegg/aws-ses-v2-local)) | no token needed; LocalStack's license does not include `sesv2` |

```bash
export LOCALSTACK_AUTH_TOKEN=...
# Podman: export DOCKER_HOST=unix://$(podman machine inspect --format '{{.ConnectionInfo.PodmanSocket.Path}}') TESTCONTAINERS_RYUK_DISABLED=true
./gradlew integrationTest
```

## Releasing to Maven Central (Sonatype Central Portal)

1. Verify namespace `io.github.davidkhala` in [Sonatype Central Portal](https://central.sonatype.com/).
2. Configure the 5 GitHub Actions repository secrets (`MAVEN_CENTRAL_USERNAME`, `MAVEN_CENTRAL_PASSWORD`, `SIGNING_IN_MEMORY_KEY`, `SIGNING_IN_MEMORY_KEY_ID`, `SIGNING_IN_MEMORY_KEY_PASSWORD`), for example via `java-common/scripts/maven_central_setup.py apply --repo davidkhala/aws-collection`.
3. Push a tag matching `java-spring-v*` or trigger `workflow_dispatch` on `.github/workflows/java-spring.yaml` (which publishes via `davidkhala/publish-maven-central@main`).
