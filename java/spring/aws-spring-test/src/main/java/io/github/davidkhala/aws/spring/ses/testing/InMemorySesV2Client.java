package io.github.davidkhala.aws.spring.ses.testing;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import software.amazon.awssdk.services.sesv2.SesV2Client;
import software.amazon.awssdk.services.sesv2.model.SendEmailRequest;
import software.amazon.awssdk.services.sesv2.model.SendEmailResponse;

/**
 * An in-memory {@link SesV2Client} test double recording {@link SendEmailRequest} calls with
 * optional one-shot failure injection.
 */
public class InMemorySesV2Client implements SesV2Client {

  private final CopyOnWriteArrayList<SendEmailRequest> sentRequests = new CopyOnWriteArrayList<>();
  private final AtomicInteger sequence = new AtomicInteger(0);
  private final AtomicReference<RuntimeException> nextFailure = new AtomicReference<>();

  @Override
  public String serviceName() {
    return "ses";
  }

  @Override
  public void close() {
    // nothing to release
  }

  @Override
  public SendEmailResponse sendEmail(SendEmailRequest request) {
    RuntimeException failure = nextFailure.getAndSet(null);
    if (failure != null) {
      throw failure;
    }
    sentRequests.add(request);
    String messageId = "in-memory-msg-" + sequence.incrementAndGet();
    return SendEmailResponse.builder().messageId(messageId).build();
  }

  /** Returns an immutable snapshot of all captured {@link SendEmailRequest} instances. */
  public List<SendEmailRequest> sentRequests() {
    return List.copyOf(sentRequests);
  }

  /** Returns the most recently captured {@link SendEmailRequest}, if any. */
  public Optional<SendEmailRequest> lastRequest() {
    int size = sentRequests.size();
    return size == 0 ? Optional.empty() : Optional.of(sentRequests.get(size - 1));
  }

  /**
   * Injects a one-shot {@link RuntimeException} to be thrown on the next {@code sendEmail} call.
   */
  public void setNextFailure(RuntimeException failure) {
    nextFailure.set(failure);
  }

  /** Clears all recorded requests, sequence numbers, and any pending failure injection. */
  public void clear() {
    sentRequests.clear();
    sequence.set(0);
    nextFailure.set(null);
  }
}
