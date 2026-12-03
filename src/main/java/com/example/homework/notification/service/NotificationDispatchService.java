package com.example.homework.notification.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.example.homework.notification.api.NotificationResponseDto;
import com.example.homework.notification.channel.NotificationChannelAdapter;
import com.example.homework.notification.exception.NotificationDispatchException;
import com.example.homework.notification.exception.NotificationRejectedException;
import com.example.homework.notification.exception.UnsupportedNotificationTypeException;
import com.example.homework.notification.repository.NotificationAttemptRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class NotificationDispatchService {
  private static final Logger logger = LoggerFactory.getLogger(NotificationDispatchService.class);

  private final NotificationAttemptRepository repository;
  private final Map<String, NotificationChannelAdapter> channelAdapters;

  public NotificationDispatchService(NotificationAttemptRepository repository,
      List<NotificationChannelAdapter> adapters) {
    this.repository = repository;
    this.channelAdapters = new HashMap<>();
    for (NotificationChannelAdapter adapter : adapters) {
      channelAdapters.put(adapter.getChannel(), adapter);
    }
  }

  public synchronized NotificationResponseDto dispatch(String type, String target, String payload) {
    String normalizedType = type != null ? type.trim().toUpperCase() : "";
    String normalizedTarget = target != null ? target.trim() : null;
    String normalizedPayload = payload != null ? payload : "";

    if (normalizedType.isEmpty()) {
      throw new IllegalArgumentException("Type is mandatory.");
    }

    if (normalizedTarget == null || normalizedTarget.isEmpty()) {
      throw new IllegalArgumentException("Target is mandatory.");
    }

    if (repository.isBlockedOrRateLimited(normalizedTarget)) {
      throw new NotificationRejectedException(
          "Business Rule Violation: User is blacklisted or rate-limited by DB policy.");
    }

    long id = repository.openAttempt(normalizedType, normalizedTarget, normalizedPayload);

    if (repository.getGlobalFailureCount() >= 3) {
      repository.markAsSkipped(id, "Circuit breaker OPEN via database state.");
      throw new NotificationRejectedException("Circuit breaker OPEN via database state.");
    }

    NotificationChannelAdapter adapter = channelAdapters.get(normalizedType);
    if (adapter == null) {
      logger.info("LOGGING TO DB: Unknown type attempted -> {}", type);
      repository.recordUnsupportedType(id, normalizedType);
      throw new UnsupportedNotificationTypeException(normalizedType);
    }

    try {
      adapter.send(normalizedTarget, normalizedPayload);
      repository.resetFailures(id);
      return repository.getById(id);
    } catch (NotificationDispatchException e) {
      repository.recordFailure(id, normalizedTarget, e.getMessage());
      throw e;
    } catch (Exception e) {
      repository.recordFailure(id, normalizedTarget, e.getMessage());
      throw new NotificationDispatchException(e.getMessage(), e);
    }
  }

  public List<NotificationResponseDto> getHistory() {
    return repository.getHistory();
  }

  public NotificationResponseDto getLatestState() {
    return repository.getLatest();
  }
}
