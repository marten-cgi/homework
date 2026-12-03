package com.example.homework.notification.channel;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class SmsChannelAdapter implements NotificationChannelAdapter {
  private static final Logger logger = LoggerFactory.getLogger(SmsChannelAdapter.class);

  @Override
  public String getChannel() {
    return "SMS";
  }

  @Override
  public void send(String target, String payload) {
    logger.info("[SMS] {} -> {}", target, payload);
  }
}
