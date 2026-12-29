# aws-spring (`io.github.davidkhala:aws-spring-*`)

Lightweight Spring Boot 4 / Java 25 auto-configuration starters wrapping the official **AWS SDK for Java v2** directly (without `io.awspring.cloud` and excluding `netty-nio-client` for synchronous clients).

## Modules

| Artifact | Description |
|---|---|
| `io.github.davidkhala:aws-spring-core` | Shared `aws.spring.*` properties, `DefaultCredentialsProvider` (`sts` on runtime classpath for EKS Pod Identity / IRSA), and client builder helpers |
| `io.github.davidkhala:aws-spring-s3` | `S3Client` + `S3StorageFactory` auto-configuration and bucket-bound `S3StorageService` (`aws.spring.s3.*`) |

## Usage (Gradle)

```groovy
repositories {
    mavenCentral()
}

dependencies {
    implementation 'io.github.davidkhala:aws-spring-s3:0.1.0'
}
```

### Multi-Bucket `S3StorageFactory` & `S3StorageService` API

`S3AutoConfiguration` registers a shared `S3Client` and `S3StorageFactory`. Each domain service injects `S3StorageFactory` and binds its own bucket (zero repeated client/KMS config, no `@Qualifier` needed):

```java
@Service
public class ReportStorage {
  private final S3StorageService s3;

  public ReportStorage(S3StorageFactory factory, @Value("${app.reports.bucket}") String bucket) {
    this.s3 = factory.forBucket(bucket); // uses shared S3Client & default aws.spring.s3.kms-key-id
    // Or override KMS per bucket: factory.forBucketWithKms(bucket, customKmsKeyId)
  }
}
```

`S3StorageService` exposes non-overloaded operations bound to its constructor bucket:
- `bucket()`
- `uploadBytes(key, content, contentType)`
- `uploadStream(key, content, contentLength, contentType)`
- `download(key)`
- `openStream(key)`
- `exists(key)`
- `delete(key)`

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
      region: ${AWS_S3_REGION:}
      kms-key-id: ${AWS_S3_KMS_KEY_ID:}
      endpoint: ${AWS_S3_ENDPOINT:}
      path-style-access: ${AWS_S3_PATH_STYLE_ACCESS:false}
```

## Local Verification

```bash
./gradlew spotlessCheck test publishToMavenLocal
```

## Releasing to Maven Central (Sonatype Central Portal)

1. Verify namespace `io.github.davidkhala` in [Sonatype Central Portal](https://central.sonatype.com/).
2. Configure the 5 GitHub Actions repository secrets (`MAVEN_CENTRAL_USERNAME`, `MAVEN_CENTRAL_PASSWORD`, `SIGNING_IN_MEMORY_KEY`, `SIGNING_IN_MEMORY_KEY_ID`, `SIGNING_IN_MEMORY_KEY_PASSWORD`), for example via `java-common/scripts/maven_central_setup.py apply --repo davidkhala/aws-collection`.
3. Push a tag matching `java-spring-v*` (for example `java-spring-v0.1.0`) or trigger `workflow_dispatch` on `.github/workflows/java-spring.yaml` (which publishes via `davidkhala/publish-maven-central@main`).
