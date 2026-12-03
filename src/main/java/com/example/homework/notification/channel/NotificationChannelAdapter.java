package com.example.homework.notification.channel;

public interface NotificationChannelAdapter {
  String getChannel();

  void send(String target, String payload) throws Exception;
}
