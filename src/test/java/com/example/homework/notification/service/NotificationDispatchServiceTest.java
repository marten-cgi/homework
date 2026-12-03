package com.example.homework.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import com.example.homework.notification.api.NotificationResponseDto;
import com.example.homework.notification.channel.NotificationChannelAdapter;
import com.example.homework.notification.exception.NotificationDispatchException;
import com.example.homework.notification.exception.NotificationRejectedException;
import com.example.homework.notification.exception.UnsupportedNotificationTypeException;
import com.example.homework.notification.repository.NotificationAttemptRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class NotificationDispatchServiceTest {

  private NotificationAttemptRepository repository;
  private NotificationChannelAdapter emailAdapter;
  private NotificationDispatchService service;

  @BeforeEach
  public void setUp() {
    repository = mock(NotificationAttemptRepository.class);
    emailAdapter = mock(NotificationChannelAdapter.class);
    NotificationChannelAdapter smsAdapter = mock(NotificationChannelAdapter.class);
    NotificationChannelAdapter pushAdapter = mock(NotificationChannelAdapter.class);

    when(emailAdapter.getChannel()).thenReturn("EMAIL");
    when(smsAdapter.getChannel()).thenReturn("SMS");
    when(pushAdapter.getChannel()).thenReturn("PUSH");

    service = new NotificationDispatchService(repository,
        List.of(emailAdapter, smsAdapter, pushAdapter));
  }

  @Test
  public void successfulDispatchResetsAndReturnsStoredAttempt() throws Exception {
    NotificationResponseDto stored = response(12, "EMAIL", "S");
    when(repository.openAttempt("EMAIL", "buyer@example.com", "hello")).thenReturn(12L);
    when(repository.getById(12L)).thenReturn(stored);

    NotificationResponseDto result = service.dispatch(" email ", " buyer@example.com ", "hello");

    assertThat(result).isSameAs(stored);
    verify(emailAdapter).send("buyer@example.com", "hello");
    verify(repository).resetFailures(12L);
  }

  @Test
  public void blockedTargetIsRejectedBeforeOpeningAttempt() {
    when(repository.isBlockedOrRateLimited("blocked-user@example.com")).thenReturn(true);

    NotificationRejectedException error = assertThrows(NotificationRejectedException.class,
        () -> service.dispatch("SMS", "blocked-user@example.com", "hello"));

    assertThat(error.getMessage())
        .isEqualTo("Business Rule Violation: User is blacklisted or rate-limited by DB policy.");
    verify(repository, never()).openAttempt(anyString(), anyString(), anyString());
  }

  @Test
  public void unsupportedTypeIsRecordedAndRejected() {
    when(repository.openAttempt("FAX", "ops@example.com", "hello")).thenReturn(20L);

    UnsupportedNotificationTypeException error = assertThrows(
        UnsupportedNotificationTypeException.class,
        () -> service.dispatch("fax", "ops@example.com", "hello"));

    assertThat(error.getMessage()).isEqualTo("Unsupported type: FAX");
    verify(repository).recordUnsupportedType(20L, "FAX");
  }

  @Test
  public void openCircuitBreakerSkipsAttemptAndRejects() {
    when(repository.openAttempt("SMS", "ok-user@example.com", "hello")).thenReturn(30L);
    when(repository.getGlobalFailureCount()).thenReturn(3);

    NotificationRejectedException error = assertThrows(NotificationRejectedException.class,
        () -> service.dispatch("SMS", "ok-user@example.com", "hello"));

    assertThat(error.getMessage()).isEqualTo("Circuit breaker OPEN via database state.");
    verify(repository).markAsSkipped(30L, "Circuit breaker OPEN via database state.");
  }

  @Test
  public void adapterFailureIsRecordedAndPropagated() throws Exception {
    when(repository.openAttempt("EMAIL", "error-user@example.com", "boom")).thenReturn(40L);
    doThrow(new NotificationDispatchException("SMTP Timeout")).when(emailAdapter)
        .send("error-user@example.com", "boom");

    NotificationDispatchException error = assertThrows(NotificationDispatchException.class,
        () -> service.dispatch("EMAIL", "error-user@example.com", "boom"));

    assertThat(error.getMessage()).isEqualTo("SMTP Timeout");
    assertThat(error.getCause()).isNull();
    verify(repository).recordFailure(40L, "error-user@example.com", "SMTP Timeout");
  }

  @Test
  public void mandatoryTargetIsRejectedBeforeRepositoryAccess() {
    IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
        () -> service.dispatch("EMAIL", "  ", "hello"));

    assertThat(error.getMessage()).isEqualTo("Target is mandatory.");
    verify(repository, never()).openAttempt(anyString(), anyString(), anyString());
  }

  @Test
  public void historyAndLatestAreDelegatedToRepository() {
    NotificationResponseDto latest = response(50, "SMS", "S");
    when(repository.getHistory()).thenReturn(List.of(latest));
    when(repository.getLatest()).thenReturn(latest);

    assertThat(service.getHistory()).containsExactly(latest);
    assertThat(service.getLatestState()).isSameAs(latest);
  }

  private static NotificationResponseDto response(long id, String type, String status) {
    return new NotificationResponseDto(id, type, null, null, status, 0, 0, null, null, null, null);
  }
}
