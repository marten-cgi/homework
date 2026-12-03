package com.example.homework.notification.entity;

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

  public long getId() {
    return id;
  }

  public String getType() {
    return type;
  }

  public void setType(String type) {
    this.type = type;
  }

  public String getTarget() {
    return target;
  }

  public void setTarget(String target) {
    this.target = target;
  }

  public String getPayload() {
    return payload;
  }

  public void setPayload(String payload) {
    this.payload = payload;
  }

  public String getStatus() {
    return status;
  }

  public void setStatus(String status) {
    this.status = status;
  }

  public int getFailureCount() {
    return failureCount;
  }

  public void setFailureCount(int failureCount) {
    this.failureCount = failureCount;
  }

  public int getDispatchCount() {
    return dispatchCount;
  }

  public void setDispatchCount(int dispatchCount) {
    this.dispatchCount = dispatchCount;
  }

  public String getBlocked() {
    return blocked;
  }

  public void setBlocked(String blocked) {
    this.blocked = blocked;
  }

  public String getMessage() {
    return message;
  }

  public void setMessage(String message) {
    this.message = message;
  }

  public Timestamp getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(Timestamp createdAt) {
    this.createdAt = createdAt;
  }

  public Timestamp getUpdatedAt() {
    return updatedAt;
  }

  public void setUpdatedAt(Timestamp updatedAt) {
    this.updatedAt = updatedAt;
  }
}
