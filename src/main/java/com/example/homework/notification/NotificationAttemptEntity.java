package com.example.homework.notification;

import java.sql.Timestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

@Entity(name = "NotificationAttempt")
@Table(name = "ntf_tx")
public class NotificationAttemptEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id")
  long id;
  @Column(name = "tp", nullable = false, length = 32)
  String type;
  @Column(name = "tgt", nullable = false)
  String target;
  @Lob
  @Column(name = "pld")
  String payload;
  @Column(name = "st", nullable = false, length = 1)
  String status;
  @Column(name = "fc", nullable = false)
  int failureCount;
  @Column(name = "dc", nullable = false)
  int dispatchCount;
  @Column(name = "bl", nullable = false, length = 1)
  String blocked;
  @Column(name = "lm")
  String message;
  @Column(name = "crt", nullable = false)
  Timestamp createdAt;
  @Column(name = "upd", nullable = false)
  Timestamp updatedAt;
}
