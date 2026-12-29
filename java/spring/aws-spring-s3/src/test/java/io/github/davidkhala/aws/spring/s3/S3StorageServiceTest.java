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
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectResponse;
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

  @Test
  void constructorValidatesInputsAndTrimsBucket() {
    S3Client s3 = mock(S3Client.class);

    assertThatThrownBy(() -> new S3StorageService(null, "bkt", ""))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> new S3StorageService(s3, null, ""))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new S3StorageService(s3, "  ", ""))
        .isInstanceOf(IllegalArgumentException.class);

    S3StorageService service = new S3StorageService(s3, "  my-bucket  ", null);
    assertThat(service.bucket()).isEqualTo("my-bucket");
  }

  @Test
  void uploadBytesSetsContentTypeAndKmsWhenConfigured() throws Exception {
    S3Client s3 = mock(S3Client.class);
    when(s3.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
        .thenReturn(PutObjectResponse.builder().eTag("etag-1").build());

    S3StorageService service =
        new S3StorageService(s3, "example-upload-bucket", "alias/example-kms");
    byte[] payload = "hello-s3".getBytes(StandardCharsets.UTF_8);

    PutObjectResponse response = service.uploadBytes("202612/file.zip", payload, "application/zip");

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
  void uploadStreamTransfersKnownLengthAndRejectsNegativeLength() {
    S3Client s3 = mock(S3Client.class);
    when(s3.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
        .thenReturn(PutObjectResponse.builder().eTag("etag-stream").build());

    S3StorageService service = new S3StorageService(s3, "example-reports-bucket", "");
    byte[] payload = "stream-body".getBytes(StandardCharsets.UTF_8);

    PutObjectResponse response =
        service.uploadStream(
            "reports/202612.csv", new ByteArrayInputStream(payload), payload.length, "text/csv");

    assertThat(response.eTag()).isEqualTo("etag-stream");
    ArgumentCaptor<PutObjectRequest> reqCap = ArgumentCaptor.forClass(PutObjectRequest.class);
    ArgumentCaptor<RequestBody> bodyCap = ArgumentCaptor.forClass(RequestBody.class);
    verify(s3).putObject(reqCap.capture(), bodyCap.capture());
    assertThat(reqCap.getValue().bucket()).isEqualTo("example-reports-bucket");
    assertThat(bodyCap.getValue().optionalContentLength()).contains((long) payload.length);

    assertThatThrownBy(() ->
            service.uploadStream(
                "reports/bad.csv", new ByteArrayInputStream(payload), -1L, "text/csv"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void downloadReturnsBytesOrEmptyOnNoSuchKey() {
    S3Client s3 = mock(S3Client.class);
    byte[] expected = "data".getBytes(StandardCharsets.UTF_8);
    when(s3.getObjectAsBytes(any(GetObjectRequest.class)))
        .thenReturn(ResponseBytes.fromByteArray(GetObjectResponse.builder().build(), expected))
        .thenThrow(NoSuchKeyException.builder().message("missing").build());

    S3StorageService service = new S3StorageService(s3, "default-bucket", "");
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

    S3StorageService service = new S3StorageService(s3, "bkt", "");
    Optional<ResponseInputStream<GetObjectResponse>> opened =
        service.openStream("templates/manual.pdf");
    assertThat(opened).isPresent();
    try (var stream = opened.get()) {
      assertThat(stream.readAllBytes()).isEqualTo(expected);
    }
    assertThat(service.openStream("templates/absent.pdf")).isEmpty();
  }

  @Test
  void existsHandlesSuccessAndNotFound() {
    S3Client s3 = mock(S3Client.class);
    when(s3.headObject(any(HeadObjectRequest.class)))
        .thenReturn(HeadObjectResponse.builder().build())
        .thenThrow(NoSuchKeyException.builder().message("missing").build())
        .thenThrow(S3Exception.builder().statusCode(404).message("Not Found").build());

    S3StorageService service = new S3StorageService(s3, "bkt", "");
    assertThat(service.exists("ok.txt")).isTrue();
    assertThat(service.exists("missing1.txt")).isFalse();
    assertThat(service.exists("missing2.txt")).isFalse();
  }

  @Test
  void deleteSendsBucketAndKey() {
    S3Client s3 = mock(S3Client.class);
    when(s3.deleteObject(any(DeleteObjectRequest.class)))
        .thenReturn(DeleteObjectResponse.builder().deleteMarker(true).build());

    S3StorageService service = new S3StorageService(s3, "bkt", "");
    DeleteObjectResponse response = service.delete("old/file.txt");

    assertThat(response.deleteMarker()).isTrue();
    ArgumentCaptor<DeleteObjectRequest> reqCap = ArgumentCaptor.forClass(DeleteObjectRequest.class);
    verify(s3).deleteObject(reqCap.capture());
    assertThat(reqCap.getValue().bucket()).isEqualTo("bkt");
    assertThat(reqCap.getValue().key()).isEqualTo("old/file.txt");
  }

  @Test
  void rejectsUnsafeKeys() {
    S3Client s3 = mock(S3Client.class);
    S3StorageService service = new S3StorageService(s3, "bkt", "");

    for (String badKey : new String[] {"", " ", "/leading", "../escape", "a\\b"}) {
      assertThatThrownBy(() -> service.download(badKey))
          .isInstanceOf(IllegalArgumentException.class);
    }
  }
}
