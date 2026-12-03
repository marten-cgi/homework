package com.example.homework.notification;

public interface NotificationChannelAdapter {
  String getChannel();

  void send(String target, String payload) throws Exception;
}
