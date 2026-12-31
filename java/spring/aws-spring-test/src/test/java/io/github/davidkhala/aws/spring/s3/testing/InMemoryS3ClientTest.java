package io.github.davidkhala.aws.spring.s3.testing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.davidkhala.aws.spring.s3.S3StorageService;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.s3.model.S3Exception;

class InMemoryS3ClientTest {

  @Test
  void supportsS3StorageServiceCrudConditionalPutAndStreaming() throws Exception {
    InMemoryS3Client client = new InMemoryS3Client();
    S3StorageService storage = new S3StorageService(client, "bkt", "");

    byte[] data = "hello".getBytes(StandardCharsets.UTF_8);
    assertThat(storage.uploadBytesIfAbsent("a.txt", data, "text/plain")).isPresent();
    assertThat(storage.uploadBytesIfAbsent("a.txt", data, "text/plain")).isEmpty();
    assertThat(storage.exists("a.txt")).isTrue();
    assertThat(storage.download("a.txt")).contains(data);
    try (var stream = storage.openStream("a.txt").orElseThrow()) {
      assertThat(stream.readAllBytes()).isEqualTo(data);
    }
    assertThat(client.listKeys("bkt")).containsExactly("a.txt");

    storage.delete("a.txt");
    assertThat(storage.exists("a.txt")).isFalse();
  }

  @Test
  void supportsFailureInjection() {
    InMemoryS3Client client = new InMemoryS3Client();
    S3StorageService storage = new S3StorageService(client, "bkt", "");

    client.failPutAfter("bkt", 1);
    storage.uploadBytes("1.txt", new byte[] {1}, null);
    assertThatThrownBy(() -> storage.uploadBytes("2.txt", new byte[] {2}, null))
        .isInstanceOf(S3Exception.class);

    client.clearAll();
    client.setFailOnPut("bkt", true);
    assertThatThrownBy(() -> storage.uploadBytes("3.txt", new byte[] {3}, null))
        .isInstanceOf(S3Exception.class);
  }
}
