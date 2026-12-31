package io.github.davidkhala.aws.spring.s3;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.davidkhala.aws.spring.core.AwsCoreAutoConfiguration;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import software.amazon.awssdk.auth.credentials.AnonymousCredentialsProvider;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.model.ServerSideEncryption;

class S3AutoConfigurationTest {

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner()
          .withConfiguration(
              AutoConfigurations.of(AwsCoreAutoConfiguration.class, S3AutoConfiguration.class))
          .withBean(AwsCredentialsProvider.class, AnonymousCredentialsProvider::create);

  @Test
  void registersS3ClientAndStorageFactoryWithoutGlobalStorageService() {
    contextRunner
        .withPropertyValues(
            "aws.spring.s3.region=ap-east-1", "aws.spring.s3.kms-key-id=alias/default-kms")
        .run(context -> {
          assertThat(context).hasSingleBean(S3Client.class);
          assertThat(context).hasSingleBean(S3StorageFactory.class);
          assertThat(context).doesNotHaveBean(S3StorageService.class);
          assertThat(context.getBean(S3Client.class).serviceClientConfiguration().region())
              .isEqualTo(Region.AP_EAST_1);

          S3StorageFactory factory = context.getBean(S3StorageFactory.class);
          assertThat(factory.forBucket("uploads").bucket()).isEqualTo("uploads");
          assertThat(factory.forBucketIfConfigured(" ")).isEmpty();
          assertThat(factory.forBucketIfConfigured("reports")).isPresent();
        });
  }

  @Test
  void appliesS3ClientBuilderCustomizerAndTreatForbiddenAsAbsent() {
    contextRunner
        .withPropertyValues("aws.spring.s3.treat-forbidden-as-absent=true")
        .withBean(
            S3ClientBuilderCustomizer.class, () -> builder -> builder.region(Region.AP_EAST_1))
        .run(context -> {
          assertThat(context.getBean(S3Client.class).serviceClientConfiguration().region())
              .isEqualTo(Region.AP_EAST_1);
        });

    S3Client mockClient = mock(S3Client.class);
    when(mockClient.headObject(
            any(software.amazon.awssdk.services.s3.model.HeadObjectRequest.class)))
        .thenThrow(S3Exception.builder().statusCode(403).message("AccessDenied").build());

    S3StorageFactory factory = new S3StorageFactory(mockClient, "", true);
    assertThat(factory.forBucket("templates").exists("missing.xlsx")).isFalse();
  }

  @Test
  void factoryAppliesDefaultAndCustomKmsKeyIds() {
    S3Client mockClient = mock(S3Client.class);
    when(mockClient.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
        .thenReturn(PutObjectResponse.builder().eTag("etag").build());

    S3StorageFactory factory = new S3StorageFactory(mockClient, "alias/default-kms");
    factory.forBucket("uploads").uploadBytes("a.txt", new byte[] {1}, "text/plain");
    factory
        .forBucketWithKms("reports", "alias/custom-kms")
        .uploadBytes("b.txt", new byte[] {2}, "text/plain");

    ArgumentCaptor<PutObjectRequest> reqCap = ArgumentCaptor.forClass(PutObjectRequest.class);
    verify(mockClient, org.mockito.Mockito.times(2))
        .putObject(reqCap.capture(), any(RequestBody.class));

    assertThat(reqCap.getAllValues().get(0).bucket()).isEqualTo("uploads");
    assertThat(reqCap.getAllValues().get(0).serverSideEncryption())
        .isEqualTo(ServerSideEncryption.AWS_KMS);
    assertThat(reqCap.getAllValues().get(0).ssekmsKeyId()).isEqualTo("alias/default-kms");

    assertThat(reqCap.getAllValues().get(1).bucket()).isEqualTo("reports");
    assertThat(reqCap.getAllValues().get(1).ssekmsKeyId()).isEqualTo("alias/custom-kms");
  }

  @Test
  void fallsBackToCoreRegionWhenS3RegionOmitted() {
    contextRunner
        .withPropertyValues("aws.spring.region=us-east-1")
        .run(context -> {
          assertThat(context).hasSingleBean(S3Client.class);
          assertThat(context).hasSingleBean(S3StorageFactory.class);
          assertThat(context.getBean(S3Client.class).serviceClientConfiguration().region())
              .isEqualTo(Region.US_EAST_1);
        });
  }

  @Test
  void disabledWhenPropertyIsFalse() {
    contextRunner
        .withPropertyValues("aws.spring.s3.enabled=false")
        .run(context -> {
          assertThat(context).doesNotHaveBean(S3Client.class);
          assertThat(context).doesNotHaveBean(S3StorageFactory.class);
        });
  }

  @Test
  void backsOffWhenCustomBeansAreProvided() {
    S3Client customClient = mock(S3Client.class);
    S3StorageFactory customFactory = new S3StorageFactory(customClient, "");

    contextRunner
        .withPropertyValues("aws.spring.s3.region=ap-east-1")
        .withBean("customS3Client", S3Client.class, () -> customClient)
        .withBean("customS3StorageFactory", S3StorageFactory.class, () -> customFactory)
        .run(context -> {
          assertThat(context).hasSingleBean(S3Client.class);
          assertThat(context).hasSingleBean(S3StorageFactory.class);
          assertThat(context.getBean(S3Client.class)).isSameAs(customClient);
          assertThat(context.getBean(S3StorageFactory.class)).isSameAs(customFactory);
        });
  }
}
