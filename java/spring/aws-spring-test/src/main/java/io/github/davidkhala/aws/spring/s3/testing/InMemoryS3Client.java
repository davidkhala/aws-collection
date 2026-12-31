package io.github.davidkhala.aws.spring.s3.testing;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import software.amazon.awssdk.awscore.exception.AwsErrorDetails;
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

/**
 * An in-memory {@link S3Client} test double supporting {@code headObject}, {@code getObject},
 * {@code getObjectAsBytes}, {@code putObject} (including {@code If-None-Match: *}), and {@code
 * deleteObject}, with failure injection for rollback tests.
 */
public class InMemoryS3Client implements S3Client {

  private final Map<String, Map<String, byte[]>> buckets = new ConcurrentHashMap<>();
  private final Map<String, Integer> putsAllowed = new ConcurrentHashMap<>();

  @Override
  public String serviceName() {
    return "s3";
  }

  @Override
  public void close() {
    // nothing to release
  }

  @Override
  public HeadObjectResponse headObject(HeadObjectRequest request) {
    byte[] bytes = get(request.bucket(), request.key());
    if (bytes == null) {
      throw noSuchKey(request.key());
    }
    return HeadObjectResponse.builder().contentLength((long) bytes.length).build();
  }

  @Override
  public ResponseBytes<GetObjectResponse> getObjectAsBytes(GetObjectRequest request) {
    byte[] bytes = get(request.bucket(), request.key());
    if (bytes == null) {
      throw noSuchKey(request.key());
    }
    return ResponseBytes.fromByteArray(
        GetObjectResponse.builder().contentLength((long) bytes.length).build(), bytes);
  }

  @Override
  public ResponseInputStream<GetObjectResponse> getObject(GetObjectRequest request) {
    byte[] bytes = get(request.bucket(), request.key());
    if (bytes == null) {
      throw noSuchKey(request.key());
    }
    return new ResponseInputStream<>(
        GetObjectResponse.builder().contentLength((long) bytes.length).build(),
        AbortableInputStream.create(new ByteArrayInputStream(bytes)));
  }

  @Override
  public PutObjectResponse putObject(PutObjectRequest request, RequestBody body) {
    String bucket = request.bucket();
    Integer allowed = putsAllowed.get(bucket);
    if (allowed != null) {
      if (allowed <= 0) {
        throw serverError("injected put failure");
      }
      putsAllowed.put(bucket, allowed - 1);
    }
    byte[] bytes;
    try (var in = body.contentStreamProvider().newStream()) {
      bytes = in.readAllBytes();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    Map<String, byte[]> objects = buckets.computeIfAbsent(bucket, b -> new ConcurrentHashMap<>());
    if ("*".equals(request.ifNoneMatch())) {
      if (objects.putIfAbsent(request.key(), bytes) != null) {
        throw (S3Exception)
            S3Exception.builder()
                .statusCode(412)
                .message("At least one of the pre-conditions you specified did not hold")
                .awsErrorDetails(AwsErrorDetails.builder().errorCode("PreconditionFailed").build())
                .build();
      }
    } else {
      objects.put(request.key(), bytes);
    }
    return PutObjectResponse.builder().build();
  }

  @Override
  public DeleteObjectResponse deleteObject(DeleteObjectRequest request) {
    Map<String, byte[]> objects = buckets.get(request.bucket());
    if (objects != null) {
      objects.remove(request.key());
    }
    return DeleteObjectResponse.builder().build();
  }

  private static NoSuchKeyException noSuchKey(String key) {
    return (NoSuchKeyException)
        NoSuchKeyException.builder()
            .statusCode(404)
            .message("The specified key does not exist: " + key)
            .build();
  }

  private static S3Exception serverError(String message) {
    return (S3Exception)
        S3Exception.builder()
            .statusCode(500)
            .message(message)
            .awsErrorDetails(AwsErrorDetails.builder().errorCode("InternalError").build())
            .build();
  }

  /**
   * Causes every {@code putObject} to {@code bucket} to fail with HTTP 500 while {@code fail} is
   * true.
   */
  public void setFailOnPut(String bucket, boolean fail) {
    if (fail) {
      putsAllowed.put(bucket, 0);
    } else {
      putsAllowed.remove(bucket);
    }
  }

  /**
   * Allows the next {@code successes} puts to {@code bucket}, then fails subsequent puts with HTTP
   * 500.
   */
  public void failPutAfter(String bucket, int successes) {
    putsAllowed.put(bucket, successes);
  }

  /** Stores raw bytes directly into the in-memory bucket. */
  public void put(String bucket, String key, byte[] bytes) {
    buckets.computeIfAbsent(bucket, b -> new ConcurrentHashMap<>()).put(key, bytes);
  }

  /** Stores UTF-8 text directly into the in-memory bucket. */
  public void putString(String bucket, String key, String text) {
    put(bucket, key, text.getBytes(StandardCharsets.UTF_8));
  }

  /** Returns the stored bytes, or {@code null} when absent. */
  public byte[] get(String bucket, String key) {
    Map<String, byte[]> objects = buckets.get(bucket);
    return objects == null ? null : objects.get(key);
  }

  /** Returns {@code true} if the key exists in the in-memory bucket. */
  public boolean exists(String bucket, String key) {
    return get(bucket, key) != null;
  }

  /** Removes a key from the in-memory bucket. */
  public void delete(String bucket, String key) {
    Map<String, byte[]> objects = buckets.get(bucket);
    if (objects != null) {
      objects.remove(key);
    }
  }

  /** Returns sorted keys currently stored in {@code bucket}. */
  public List<String> listKeys(String bucket) {
    Map<String, byte[]> objects = buckets.get(bucket);
    return objects == null ? new ArrayList<>() : new ArrayList<>(new TreeSet<>(objects.keySet()));
  }

  /** Clears all objects and failure injections for {@code bucket}. */
  public void clear(String bucket) {
    buckets.remove(bucket);
    putsAllowed.remove(bucket);
  }

  /** Clears all buckets and failure injections. */
  public void clearAll() {
    buckets.clear();
    putsAllowed.clear();
  }
}
