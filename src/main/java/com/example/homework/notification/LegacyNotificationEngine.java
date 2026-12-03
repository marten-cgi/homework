package com.example.homework.notification;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class LegacyNotificationEngine {

  private final NotificationDispatchService dispatchService;

  @Autowired
  public LegacyNotificationEngine(NotificationDispatchService dispatchService) {
    this.dispatchService = dispatchService;
  }

  public synchronized LegacyNotificationResponse processNotification(String type, String target, String payload)
      throws Exception {
    return dispatchService.dispatch(type, target, payload);
  }

  public List<LegacyNotificationResponse> getHistory() {
    return dispatchService.getHistory();
  }

  public LegacyNotificationResponse getLatestState() {
    return dispatchService.getLatestState();
  }
}
