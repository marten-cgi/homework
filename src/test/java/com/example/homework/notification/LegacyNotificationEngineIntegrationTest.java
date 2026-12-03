package com.example.homework.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.Assert.fail;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;

@RunWith(SpringJUnit4ClassRunner.class)
@ContextConfiguration(locations = {"classpath:applicationContext.xml"})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
public class LegacyNotificationEngineIntegrationTest {

  @Autowired
  private LegacyNotificationEngine engine;

  @Test
  public void emailSuccessIsStoredAsSent() throws Exception {
    LegacyNotificationResponse response = engine.processNotification("EMAIL", "buyer@example.com", "hello");

    assertThat(response.getStatus()).isEqualTo("S");
    assertThat(response.getDispatchCount()).isEqualTo(1);
    assertThat(response.getFailureCount()).isZero();
    assertThat(engine.getHistory()).hasSize(1);
  }

  @Test
  public void smsSuccessIsStoredAsSent() throws Exception {
    LegacyNotificationResponse response = engine.processNotification("SMS", "+37251234567", "hello");

    assertThat(response.getType()).isEqualTo("SMS");
    assertThat(response.getStatus()).isEqualTo("S");
    assertThat(response.getFailureCount()).isZero();
    assertThat(engine.getHistory()).hasSize(1);
  }

  @Test
  public void pushSuccessIsStoredAsSent() throws Exception {
    LegacyNotificationResponse response = engine.processNotification("PUSH", "device-123", "hello");

    assertThat(response.getType()).isEqualTo("PUSH");
    assertThat(response.getStatus()).isEqualTo("S");
    assertThat(response.getFailureCount()).isZero();
    assertThat(engine.getHistory()).hasSize(1);
  }

  @Test
  public void fourthAttemptForTargetWithinOneMinuteIsRateLimitedWithoutRecording() throws Exception {
    for (int i = 0; i < 3; i++) {
      engine.processNotification("SMS", "buyer@example.com", "hello");
    }

    try {
      engine.processNotification("SMS", "buyer@example.com", "hello");
      fail("Expected fourth attempt to be rate-limited");
    } catch (RuntimeException ex) {
      assertThat(ex.getMessage()).isEqualTo("Business Rule Violation: User is blacklisted or rate-limited by DB policy.");
    }

    assertThat(engine.getHistory()).hasSize(3);
    assertThat(engine.getLatestState().getDispatchCount()).isEqualTo(3);
  }

  @Test
  public void failedDispatchIsRecordedWithFailureDetails() {
    try {
      engine.processNotification("EMAIL", "error-user@example.com", "boom");
      fail("Expected email failure");
    } catch (RuntimeException ex) {
      assertThat(ex.getMessage()).isEqualTo("SMTP Timeout");
    } catch (Exception ex) {
      fail("Expected RuntimeException but got: " + ex.getClass().getName());
    }

    LegacyNotificationResponse latest = engine.getLatestState();
    assertThat(latest.getStatus()).isEqualTo("E");
    assertThat(latest.getFailureCount()).isEqualTo(1);
    assertThat(latest.getTarget()).isEqualTo("error-user@example.com");
    assertThat(latest.getMessage()).isEqualTo("SMTP Timeout");
    assertThat(engine.getHistory()).hasSize(1);
  }

  @Test
  public void blockedTargetFailsBeforeDispatchIsInserted() {
    try {
      engine.processNotification("SMS", "blocked-user@example.com", "hello");
      fail("Expected blocked target to fail");
    } catch (RuntimeException ex) {
      assertThat(ex.getMessage()).isEqualTo("Business Rule Violation: User is blacklisted or rate-limited by DB policy.");
    } catch (Exception ex) {
      fail("Expected RuntimeException but got: " + ex.getClass().getName());
    }

    assertThat(engine.getHistory()).isEmpty();
  }

  @Test
  public void unsupportedTypeIsStoredAsUnknown() {
    try {
      engine.processNotification("FAX", "ops@example.com", "hello");
      fail("Expected unsupported type to fail");
    } catch (Exception ex) {
      assertThat(ex.getMessage()).isEqualTo("Unsupported type: FAX");
    }

    LegacyNotificationResponse latest = engine.getLatestState();
    assertThat(latest.getStatus()).isEqualTo("U");
    assertThat(latest.getMessage()).isEqualTo("Unsupported type: FAX");
  }

  @Test
  public void successfulDispatchResetsGlobalFailureCount() throws Exception {
    for (int i = 1; i <= 2; i++) {
      try {
        engine.processNotification("EMAIL", "error-user-" + i + "@example.com", "boom");
        fail("Expected email failure");
      } catch (RuntimeException ex) {
        assertThat(ex.getMessage()).isEqualTo("SMTP Timeout");
      }
    }

    LegacyNotificationResponse success = engine.processNotification("SMS", "buyer@example.com", "hello");
    assertThat(success.getFailureCount()).isZero();

    try {
      engine.processNotification("EMAIL", "error-user-3@example.com", "boom");
      fail("Expected email failure");
    } catch (RuntimeException ex) {
      assertThat(ex.getMessage()).isEqualTo("SMTP Timeout");
    }

    assertThat(engine.getLatestState().getFailureCount()).isEqualTo(1);
    assertThat(engine.getHistory()).hasSize(4);
  }

  @Test
  public void threeFailuresOpenCircuitBreakerForNextAttempt() {
    for (int i = 0; i < 3; i++) {
      try {
        engine.processNotification("EMAIL", "error-user@example.com", "boom");
        fail("Expected email failure");
      } catch (RuntimeException ex) {
        assertThat(ex.getMessage()).isEqualTo("SMTP Timeout");
      } catch (Exception ex) {
        fail("Expected RuntimeException but got: " + ex.getClass().getName());
      }
    }

    try {
      engine.processNotification("SMS", "ok-user@example.com", "hello");
      fail("Expected circuit breaker to reject the request");
    } catch (RuntimeException ex) {
      assertThat(ex.getMessage()).isEqualTo("Circuit breaker OPEN via database state.");
    } catch (Exception ex) {
      fail("Expected RuntimeException but got: " + ex.getClass().getName());
    }

    LegacyNotificationResponse latest = engine.getLatestState();
    assertThat(latest.getStatus()).isEqualTo("R");
    assertThat(latest.getFailureCount()).isEqualTo(3);
    assertThat(latest.getDispatchCount()).isEqualTo(4);
  }
}