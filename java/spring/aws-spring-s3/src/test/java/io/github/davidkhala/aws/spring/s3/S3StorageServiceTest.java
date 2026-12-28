package io.github.davidkhala.aws.spring.s3;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.AbortableInputStream;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.model.ServerSideEncryption;

class S3StorageServiceTest {

  private static S3Properties defaultProperties(String bucket, String kmsKeyId) {
    return new S3Properties(true, "ap-east-1", bucket, kmsKeyId, "", false, null, null);
  }

  @Test
  void uploadBytesSetsContentTypeAndKmsWhenConfigured() throws Exception {
    S3Client s3 = mock(S3Client.class);
    when(s3.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
        .thenReturn(PutObjectResponse.builder().eTag("etag-1").build());

    S3StorageService service = new S3StorageService(s3, defaultProperties("", "alias/example-kms"));
    byte[] payload = "hello-s3".getBytes(StandardCharsets.UTF_8);

    PutObjectResponse response =
        service.upload("example-upload-bucket", "202612/file.zip", payload, "application/zip");

    assertThat(response.eTag()).isEqualTo("etag-1");
    ArgumentCaptor<PutObjectRequest> reqCap = ArgumentCaptor.forClass(PutObjectRequest.class);
    ArgumentCaptor<RequestBody> bodyCap = ArgumentCaptor.forClass(RequestBody.class);
    verify(s3).putObject(reqCap.capture(), bodyCap.capture());

    PutObjectRequest req = reqCap.getValue();
    assertThat(req.bucket()).isEqualTo("example-upload-bucket");
    assertThat(req.key()).isEqualTo("202612/file.zip");
    assertThat(req.contentType()).isEqualTo("application/zip");
    assertThat(req.serverSideEncryption()).isEqualTo(ServerSideEncryption.AWS_KMS);
    assertThat(req.ssekmsKeyId()).isEqualTo("alias/example-kms");
    try (var in = bodyCap.getValue().contentStreamProvider().newStream()) {
      assertThat(in.readAllBytes()).isEqualTo(payload);
    }
  }

  @Test
  void uploadStreamTransfersKnownLength() throws Exception {
    S3Client s3 = mock(S3Client.class);
    when(s3.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
        .thenReturn(PutObjectResponse.builder().eTag("etag-stream").build());

    S3StorageService service = new S3StorageService(s3, defaultProperties("", ""));
    byte[] payload = "stream-body".getBytes(StandardCharsets.UTF_8);

    PutObjectResponse response =
        service.upload(
            "example-reports-bucket",
            "reports/202612.csv",
            new ByteArrayInputStream(payload),
            payload.length,
            "text/csv");

    assertThat(response.eTag()).isEqualTo("etag-stream");
    ArgumentCaptor<RequestBody> bodyCap = ArgumentCaptor.forClass(RequestBody.class);
    verify(s3).putObject(any(PutObjectRequest.class), bodyCap.capture());
    assertThat(bodyCap.getValue().optionalContentLength()).contains((long) payload.length);
  }

  @Test
  void defaultBucketOperationsRequireConfiguredBucket() {
    S3Client s3 = mock(S3Client.class);
    S3StorageService unconfigured = new S3StorageService(s3, defaultProperties("", ""));
    assertThatThrownBy(() -> unconfigured.upload("a.txt", new byte[] {1}, "text/plain"))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> unconfigured.download("a.txt"))
        .isInstanceOf(IllegalStateException.class);

    S3StorageService configured = new S3StorageService(s3, defaultProperties("default-bucket", ""));
    when(s3.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
        .thenReturn(PutObjectResponse.builder().eTag("etag-def").build());
    configured.upload("a.txt", new byte[] {1}, "text/plain");
    ArgumentCaptor<PutObjectRequest> reqCap = ArgumentCaptor.forClass(PutObjectRequest.class);
    verify(s3).putObject(reqCap.capture(), any(RequestBody.class));
    assertThat(reqCap.getValue().bucket()).isEqualTo("default-bucket");
  }

  @Test
  void downloadReturnsBytesOrEmptyOnNoSuchKey() {
    S3Client s3 = mock(S3Client.class);
    byte[] expected = "data".getBytes(StandardCharsets.UTF_8);
    when(s3.getObjectAsBytes(any(GetObjectRequest.class)))
        .thenReturn(ResponseBytes.fromByteArray(GetObjectResponse.builder().build(), expected))
        .thenThrow(NoSuchKeyException.builder().message("missing").build());

    S3StorageService service = new S3StorageService(s3, defaultProperties("default-bucket", ""));
    assertThat(service.download("templates/a.xlsx")).contains(expected);
    assertThat(service.download("templates/missing.xlsx")).isEmpty();
  }

  @Test
  void openStreamReturnsStreamOrEmptyOnNoSuchKey() throws Exception {
    S3Client s3 = mock(S3Client.class);
    byte[] expected = "stream".getBytes(StandardCharsets.UTF_8);
    ResponseInputStream<GetObjectResponse> responseStream =
        new ResponseInputStream<>(
            GetObjectResponse.builder().build(),
            AbortableInputStream.create(new ByteArrayInputStream(expected)));

    when(s3.getObject(any(GetObjectRequest.class)))
        .thenReturn(responseStream)
        .thenThrow(NoSuchKeyException.builder().message("missing").build());

    S3StorageService service = new S3StorageService(s3, defaultProperties("", ""));
    Optional<ResponseInputStream<GetObjectResponse>> opened =
        service.openStream("bkt", "templates/manual.pdf");
    assertThat(opened).isPresent();
    try (var stream = opened.get()) {
      assertThat(stream.readAllBytes()).isEqualTo(expected);
    }
    assertThat(service.openStream("bkt", "templates/absent.pdf")).isEmpty();
  }

  @Test
  void existsHandlesSuccessAndNotFound() {
    S3Client s3 = mock(S3Client.class);
    when(s3.headObject(any(HeadObjectRequest.class)))
        .thenReturn(HeadObjectResponse.builder().build())
        .thenThrow(NoSuchKeyException.builder().message("missing").build())
        .thenThrow(S3Exception.builder().statusCode(404).message("Not Found").build());

    S3StorageService service = new S3StorageService(s3, defaultProperties("", ""));
    assertThat(service.exists("bkt", "ok.txt")).isTrue();
    assertThat(service.exists("bkt", "missing1.txt")).isFalse();
    assertThat(service.exists("bkt", "missing2.txt")).isFalse();
  }

  @Test
  void rejectsInvalidBucketAndUnsafeKeys() {
    S3Client s3 = mock(S3Client.class);
    S3StorageService service = new S3StorageService(s3, defaultProperties("", ""));

    assertThatThrownBy(() -> service.download(" ", "ok.txt"))
        .isInstanceOf(IllegalArgumentException.class);
    for (String badKey : new String[] {"", " ", "/leading", "../escape", "a\\b"}) {
      assertThatThrownBy(() -> service.download("bkt", badKey))
          .isInstanceOf(IllegalArgumentException.class);
    }
  }
}
