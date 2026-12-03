package com.example.homework.notification;

import java.sql.Timestamp;
import java.util.List;

import jakarta.persistence.EntityManager;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional
public class HibernateNotificationAttemptRepository implements NotificationAttemptRepository {

  private static final Logger logger = LoggerFactory.getLogger(HibernateNotificationAttemptRepository.class);

  private final EntityManager entityManager;

  public HibernateNotificationAttemptRepository(EntityManager entityManager) {
    this.entityManager = entityManager;
  }

  @Override
  public boolean isBlockedOrRateLimited(String target) {
    if (target != null && target.toLowerCase().contains("blocked")) {
      return true;
    }

    Long recentCount = entityManager.createQuery(
        "select count(a) from NotificationAttempt a "
            + "where a.target = :target and a.createdAt >= :recentTime",
        Long.class)
        .setParameter("target", target)
        .setParameter("recentTime", new Timestamp(System.currentTimeMillis() - 60_000L))
        .getSingleResult();
    return recentCount >= 3;
  }

  @Override
  public long openAttempt(String type, String target, String payload) {
    int nextDispatchCount = getTotalDispatches() + 1;
    int currentFailureCount = getGlobalFailureCount();
    String blocked = (target != null && target.toLowerCase().contains("blocked")) ? "Y" : "N";
    Timestamp now = new Timestamp(System.currentTimeMillis());

    NotificationAttemptEntity attempt = new NotificationAttemptEntity();
    attempt.type = type;
    attempt.target = target;
    attempt.payload = payload;
    attempt.status = "N";
    attempt.failureCount = currentFailureCount;
    attempt.dispatchCount = nextDispatchCount;
    attempt.blocked = blocked;
    attempt.message = "START";
    attempt.createdAt = now;
    attempt.updatedAt = now;
    entityManager.persist(attempt);
    entityManager.flush();
    return attempt.id;
  }

  @Override
  public int getGlobalFailureCount() {
    List<Integer> results = entityManager.createQuery(
        "select a.failureCount from NotificationAttempt a order by a.id desc",
        Integer.class)
        .setMaxResults(1)
        .getResultList();
    return results.isEmpty() ? 0 : results.get(0);
  }

  @Override
  public void recordFailure(long id, String target, String error) {
    NotificationAttemptEntity attempt = entityManager.find(NotificationAttemptEntity.class, id);
    if (attempt != null) {
      attempt.status = "E";
      attempt.failureCount = getGlobalFailureCount() + 1;
      attempt.message = shorten(error);
      attempt.updatedAt = new Timestamp(System.currentTimeMillis());
    }
    logger.info("[DB AUDIT] Inserted failure record for {}: {}", target, error);
  }

  @Override
  public void resetFailures(long id) {
    NotificationAttemptEntity attempt = entityManager.find(NotificationAttemptEntity.class, id);
    if (attempt != null) {
      attempt.status = "S";
      attempt.failureCount = 0;
      attempt.message = "SENT";
      attempt.updatedAt = new Timestamp(System.currentTimeMillis());
    }
  }

  @Override
  public void recordUnsupportedType(long id, String type) {
    NotificationAttemptEntity attempt = entityManager.find(NotificationAttemptEntity.class, id);
    if (attempt != null) {
      attempt.status = "U";
      attempt.message = shorten("Unsupported type: " + type);
      attempt.updatedAt = new Timestamp(System.currentTimeMillis());
    }
  }

  @Override
  public void markAsSkipped(long id, String message) {
    NotificationAttemptEntity attempt = entityManager.find(NotificationAttemptEntity.class, id);
    if (attempt != null) {
      attempt.status = "R";
      attempt.message = shorten(message);
      attempt.updatedAt = new Timestamp(System.currentTimeMillis());
    }
  }

  private int getTotalDispatches() {
    return entityManager.createQuery(
        "select coalesce(max(a.dispatchCount), 0) from NotificationAttempt a",
        Integer.class)
        .getSingleResult();
  }

  @Override
  public LegacyNotificationResponse getById(long id) {
    NotificationAttemptEntity attempt = entityManager.find(NotificationAttemptEntity.class, id);
    if (attempt == null) {
      throw new EmptyResultDataAccessException(1);
    }
    return toResponse(attempt);
  }

  @Override
  public List<LegacyNotificationResponse> getHistory() {
    return entityManager.createQuery(
        "select a from NotificationAttempt a order by a.id desc",
        NotificationAttemptEntity.class)
        .setMaxResults(20)
        .getResultList()
        .stream()
        .map(this::toResponse)
        .toList();
  }

  @Override
  public LegacyNotificationResponse getLatest() {
    List<NotificationAttemptEntity> items = entityManager.createQuery(
        "select a from NotificationAttempt a order by a.id desc",
        NotificationAttemptEntity.class)
        .setMaxResults(1)
        .getResultList();
    return items.isEmpty() ? null : toResponse(items.get(0));
  }

  private LegacyNotificationResponse toResponse(NotificationAttemptEntity attempt) {
    LegacyNotificationResponse response = new LegacyNotificationResponse();
    response.setId(attempt.id);
    response.setType(attempt.type);
    response.setTarget(attempt.target);
    response.setPayload(attempt.payload);
    response.setStatus(attempt.status);
    response.setFailureCount(attempt.failureCount);
    response.setDispatchCount(attempt.dispatchCount);
    response.setBlocked(attempt.blocked);
    response.setMessage(attempt.message);
    response.setCreatedAt(attempt.createdAt);
    response.setUpdatedAt(attempt.updatedAt);
    return response;
  }

  private String shorten(String value) {
    if (value == null || value.length() <= 255) {
      return value;
    }
    return value.substring(0, 255);
  }
}
