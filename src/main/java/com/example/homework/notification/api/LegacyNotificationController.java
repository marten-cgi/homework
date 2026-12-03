package com.example.homework.notification.api;

import java.util.List;

import com.example.homework.notification.service.NotificationDispatchService;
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
  public NotificationResponseDto send(@RequestBody NotificationRequestDto request) throws Exception {
    return dispatchService.dispatch(request.type(), request.target(), request.payload());
  }

  @GetMapping("/history")
  public List<NotificationResponseDto> history() {
    return dispatchService.getHistory();
  }

  @GetMapping("/latest")
  public NotificationResponseDto latest() {
    return dispatchService.getLatestState();
  }
}