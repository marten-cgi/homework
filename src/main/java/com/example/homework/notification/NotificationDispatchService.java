package com.example.homework.notification;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class NotificationDispatchService {
  private static final Logger logger = LoggerFactory.getLogger(NotificationDispatchService.class);

  private final LegacyNotificationEngine.LegacyDatabaseManager dbManager;
  private final Map<String, NotificationChannelAdapter> channelAdapters;

  public NotificationDispatchService(JdbcTemplate jdbcTemplate, List<NotificationChannelAdapter> adapters) {
    this.dbManager = new LegacyNotificationEngine.LegacyDatabaseManager(jdbcTemplate);
    this.channelAdapters = new HashMap<>();
    for (NotificationChannelAdapter adapter : adapters) {
      channelAdapters.put(adapter.getChannel(), adapter);
    }
  }

  public synchronized LegacyNotificationResponse dispatch(String type, String target, String payload)
      throws Exception {
    String normalizedType = type != null ? type.trim().toUpperCase() : "";
    String normalizedTarget = target != null ? target.trim() : null;
    String normalizedPayload = payload != null ? payload : "";

    if (normalizedTarget == null || normalizedTarget.isEmpty()) {
      throw new IllegalArgumentException("Target is mandatory.");
    }

    if (dbManager.isUserBlacklistedOrRateLimited(normalizedTarget)) {
      throw new RuntimeException("Business Rule Violation: User is blacklisted or rate-limited by DB policy.");
    }

    long id = dbManager.openDispatch(normalizedType, normalizedTarget, normalizedPayload);

    if (dbManager.getFailureCountFromDatabase() >= 3) {
      dbManager.markAsSkipped(id, "Circuit breaker OPEN via database state.");
      throw new RuntimeException("Circuit breaker OPEN via database state.");
    }

    NotificationChannelAdapter adapter = channelAdapters.get(normalizedType);
    if (adapter == null) {
      logger.info("LOGGING TO DB: Unknown type attempted -> {}", type);
      dbManager.recordUnsupportedType(id, normalizedType);
      throw new Exception("Unsupported type: " + normalizedType);
    }

    try {
      adapter.send(normalizedTarget, normalizedPayload);
      dbManager.resetDatabaseFailures(id);
      return dbManager.getDispatchById(id);
    } catch (Exception e) {
      dbManager.recordDatabaseFailure(id, normalizedTarget, e.getMessage());
      throw e;
    }
  }

  public List<LegacyNotificationResponse> getHistory() {
    return dbManager.getHistory();
  }

  public LegacyNotificationResponse getLatestState() {
    return dbManager.getLatestState();
  }
}
