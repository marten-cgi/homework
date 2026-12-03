package com.example.homework.notification;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/legacy/notifications")
public class LegacyNotificationController {

  private final NotificationDispatchService dispatchService;

  public LegacyNotificationController(NotificationDispatchService dispatchService) {
    this.dispatchService = dispatchService;
  }

  @PostMapping("/send")
  public LegacyNotificationResponse send(@RequestBody LegacyNotificationRequest request) throws Exception {
    return dispatchService.dispatch(request.getType(), request.getTarget(), request.getPayload());
  }

  @GetMapping("/history")
  public List<LegacyNotificationResponse> history() {
    return dispatchService.getHistory();
  }

  @GetMapping("/latest")
  public LegacyNotificationResponse latest() {
    return dispatchService.getLatestState();
  }
}