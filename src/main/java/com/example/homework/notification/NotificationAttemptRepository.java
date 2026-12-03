package com.example.homework.notification;

import java.util.List;

public interface NotificationAttemptRepository {
  boolean isBlockedOrRateLimited(String target);

  long openAttempt(String type, String target, String payload);

  int getGlobalFailureCount();

  void recordFailure(long id, String target, String error);

  void resetFailures(long id);

  void recordUnsupportedType(long id, String type);

  void markAsSkipped(long id, String message);

  LegacyNotificationResponse getById(long id);

  List<LegacyNotificationResponse> getHistory();

  LegacyNotificationResponse getLatest();
}
