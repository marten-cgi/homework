package com.example.homework.notification.channel;

import com.example.homework.notification.exception.NotificationDispatchException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class EmailChannelAdapter implements NotificationChannelAdapter {
  private static final Logger logger = LoggerFactory.getLogger(EmailChannelAdapter.class);

  @Override
  public String getChannel() {
    return "EMAIL";
  }

  @Override
  public void send(String target, String payload) {
    if (target != null && target.contains("error")) {
      throw new NotificationDispatchException("SMTP Timeout");
    }
    logger.info("[EMAIL] {} -> {}", target, payload);
  }
}
