package com.example.homework.notification.repository;

import java.util.List;

import com.example.homework.notification.api.NotificationResponseDto;

public interface NotificationAttemptRepository {
  boolean isBlockedOrRateLimited(String target);

  long openAttempt(String type, String target, String payload);

  int getGlobalFailureCount();

  void recordFailure(long id, String target, String error);

  void resetFailures(long id);

  void recordUnsupportedType(long id, String type);

  void markAsSkipped(long id, String message);

  NotificationResponseDto getById(long id);

  List<NotificationResponseDto> getHistory();

  NotificationResponseDto getLatest();
}
