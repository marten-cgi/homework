package com.example.homework.notification;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.transaction.annotation.Transactional;

@RunWith(SpringRunner.class)
@SpringBootTest
@Transactional
public class HibernateNotificationAttemptRepositoryIntegrationTest {

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Autowired
  private NotificationAttemptRepository repository;

  @Test
  public void attemptsRoundTripWithDistinctIds() {
    assertThat(repository.getLatest()).isNull();
    long first = repository.openAttempt("EMAIL", "one@example.com", "hello");
    long second = repository.openAttempt("SMS", "two@example.com", "second");
    long next = repository.openAttempt("PUSH", "three", "third");

    assertThat(second).isGreaterThan(first);
    assertThat(next).isGreaterThan(second);
    LegacyNotificationResponse attempt = repository.getById(first);
    assertThat(attempt.getType()).isEqualTo("EMAIL");
    assertThat(attempt.getTarget()).isEqualTo("one@example.com");
    assertThat(attempt.getPayload()).isEqualTo("hello");
    assertThat(attempt.getStatus()).isEqualTo("N");
    assertThat(attempt.getDispatchCount()).isEqualTo(1);
    assertThat(attempt.getMessage()).isEqualTo("START");
    assertThat(attempt.getCreatedAt()).isNotNull();
    assertThat(attempt.getUpdatedAt()).isNotNull();
    assertThat(repository.getLatest().getId()).isEqualTo(next);
    assertThat(repository.getHistory()).extracting(LegacyNotificationResponse::getId)
        .containsExactly(next, second, first);
  }

  @Test
  public void generatedIdIsNotReusedAfterLatestAttemptIsDeleted() {
    long first = repository.openAttempt("EMAIL", "one", "hello");
    long deleted = repository.openAttempt("SMS", "two", "hello");
    jdbcTemplate.update("delete from ntf_tx where id = ?", deleted);

    long next = repository.openAttempt("PUSH", "three", "hello");

    assertThat(next).isGreaterThan(deleted);
    assertThat(repository.getById(next).getTarget()).isEqualTo("three");
    assertThat(repository.getById(first).getTarget()).isEqualTo("one");
  }

  @Test
  public void outcomesPreserveGlobalFailuresAndTruncateMessages() {
    long first = repository.openAttempt("EMAIL", "one", "payload");
    repository.recordFailure(first, "one", "x".repeat(300));
    assertThat(repository.getById(first).getMessage()).hasSize(255);
    assertThat(repository.getGlobalFailureCount()).isEqualTo(1);

    long second = repository.openAttempt("FAX", "two", "payload");
    repository.recordUnsupportedType(second, "FAX");
    assertThat(repository.getById(second).getStatus()).isEqualTo("U");
    assertThat(repository.getGlobalFailureCount()).isEqualTo(1);

    long third = repository.openAttempt("SMS", "three", "payload");
    repository.markAsSkipped(third, "rejected");
    assertThat(repository.getById(third).getFailureCount()).isEqualTo(1);
    assertThat(repository.getById(third).getStatus()).isEqualTo("R");
    repository.resetFailures(third);
    assertThat(repository.getById(third).getStatus()).isEqualTo("S");
    assertThat(repository.getGlobalFailureCount()).isZero();
  }

  @Test
  public void blockedAttemptAndNullFailureMessageAreHandled() {
    long id = repository.openAttempt("EMAIL", "BLOCKED-recipient", "payload");

    assertThat(repository.getById(id).getBlocked()).isEqualTo("Y");
    assertThat(repository.isBlockedOrRateLimited(null)).isFalse();

    repository.recordFailure(id, "BLOCKED-recipient", null);

    assertThat(repository.getById(id).getStatus()).isEqualTo("E");
    assertThat(repository.getById(id).getMessage()).isNull();
  }

  @Test
  public void rateLimitCountsOnlyRecentAttemptsForTheSameTarget() {
    for (int i = 0; i < 3; i++) {
      repository.openAttempt("SMS", "one", "payload");
    }
    assertThat(repository.isBlockedOrRateLimited("one")).isTrue();
    assertThat(repository.isBlockedOrRateLimited("two")).isFalse();
    assertThat(repository.isBlockedOrRateLimited("BLOCKED-user")).isTrue();

    jdbcTemplate.update("update ntf_tx set crt = dateadd('minute', -2, current_timestamp)");
    assertThat(repository.isBlockedOrRateLimited("one")).isFalse();
  }
}
