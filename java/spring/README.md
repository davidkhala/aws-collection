# aws-spring (`io.github.davidkhala:aws-spring-*`)

Lightweight Spring Boot 4 / Java 25 auto-configuration starters wrapping the official **AWS SDK for Java v2** directly (without `io.awspring.cloud` and excluding `netty-nio-client` for synchronous clients).

## Modules

| Artifact | Description |
|---|---|
| `io.github.davidkhala:aws-spring-core` | Shared `aws.spring.*` properties, `DefaultCredentialsProvider` (`sts` on runtime classpath for EKS Pod Identity / IRSA), and client builder helpers |
| `io.github.davidkhala:aws-spring-s3` | `S3Client` auto-configuration and `S3StorageService` (`aws.spring.s3.*`) |

## Usage (Gradle)

```groovy
repositories {
    mavenCentral()
}

dependencies {
    implementation 'io.github.davidkhala:aws-spring-s3:0.1.0'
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
      region: ${AWS_S3_REGION:}
      bucket: ${AWS_S3_BUCKET:}
      kms-key-id: ${AWS_S3_KMS_KEY_ID:}
      endpoint: ${AWS_S3_ENDPOINT:}
      path-style-access: ${AWS_S3_PATH_STYLE_ACCESS:false}
```

## Local Verification

```bash
./gradlew spotlessCheck test publishToMavenLocal
```

## Releasing to Maven Central (Sonatype Central Portal)

1. Verify namespace `io.github.davidkhala` in [Sonatype Central Portal](https://central.sonatype.com/) and generate a Portal User Token.
2. Generate/export an ASCII-armored GPG private key (`gpg --export-secret-keys --armor <KEY_ID>`).
3. Configure GitHub Actions repository secrets in `davidkhala/aws-collection`:
   - `MAVEN_CENTRAL_USERNAME`
   - `MAVEN_CENTRAL_PASSWORD`
   - `SIGNING_IN_MEMORY_KEY`
   - `SIGNING_IN_MEMORY_KEY_ID` (last 8 hex chars of key fingerprint)
   - `SIGNING_IN_MEMORY_KEY_PASSWORD`
4. Push a tag matching `java-spring-v*` (for example `java-spring-v0.1.0`) or trigger `workflow_dispatch` on `.github/workflows/java-spring.yaml`.
