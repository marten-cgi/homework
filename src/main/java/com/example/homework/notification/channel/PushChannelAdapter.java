package com.example.homework.notification.channel;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class PushChannelAdapter implements NotificationChannelAdapter {
  private static final Logger logger = LoggerFactory.getLogger(PushChannelAdapter.class);

  @Override
  public String getChannel() {
    return "PUSH";
  }

  @Override
  public void send(String target, String payload) {
    logger.info("[PUSH] {} -> {}", target, payload);
  }
}
