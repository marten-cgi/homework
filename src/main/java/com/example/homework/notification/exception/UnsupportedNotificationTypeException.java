package com.example.homework.notification.exception;

public class UnsupportedNotificationTypeException extends RuntimeException {
  public UnsupportedNotificationTypeException(String type) {
    super("Unsupported type: " + type);
  }
}
