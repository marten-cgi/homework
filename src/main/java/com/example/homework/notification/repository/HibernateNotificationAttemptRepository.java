package com.example.homework.notification.repository;

import java.sql.Timestamp;
import java.util.List;

import com.example.homework.notification.api.NotificationResponseDto;
import com.example.homework.notification.entity.NotificationAttemptEntity;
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
    attempt.setType(type);
    attempt.setTarget(target);
    attempt.setPayload(payload);
    attempt.setStatus("N");
    attempt.setFailureCount(currentFailureCount);
    attempt.setDispatchCount(nextDispatchCount);
    attempt.setBlocked(blocked);
    attempt.setMessage("START");
    attempt.setCreatedAt(now);
    attempt.setUpdatedAt(now);
    entityManager.persist(attempt);
    entityManager.flush();
    return attempt.getId();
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
      attempt.setStatus("E");
      attempt.setFailureCount(getGlobalFailureCount() + 1);
      attempt.setMessage(shorten(error));
      attempt.setUpdatedAt(new Timestamp(System.currentTimeMillis()));
    }
    logger.info("[DB AUDIT] Inserted failure record for {}: {}", target, error);
  }

  @Override
  public void resetFailures(long id) {
    NotificationAttemptEntity attempt = entityManager.find(NotificationAttemptEntity.class, id);
    if (attempt != null) {
      attempt.setStatus("S");
      attempt.setFailureCount(0);
      attempt.setMessage("SENT");
      attempt.setUpdatedAt(new Timestamp(System.currentTimeMillis()));
    }
  }

  @Override
  public void recordUnsupportedType(long id, String type) {
    NotificationAttemptEntity attempt = entityManager.find(NotificationAttemptEntity.class, id);
    if (attempt != null) {
      attempt.setStatus("U");
      attempt.setMessage(shorten("Unsupported type: " + type));
      attempt.setUpdatedAt(new Timestamp(System.currentTimeMillis()));
    }
  }

  @Override
  public void markAsSkipped(long id, String message) {
    NotificationAttemptEntity attempt = entityManager.find(NotificationAttemptEntity.class, id);
    if (attempt != null) {
      attempt.setStatus("R");
      attempt.setMessage(shorten(message));
      attempt.setUpdatedAt(new Timestamp(System.currentTimeMillis()));
    }
  }

  private int getTotalDispatches() {
    return entityManager.createQuery(
        "select coalesce(max(a.dispatchCount), 0) from NotificationAttempt a",
        Integer.class)
        .getSingleResult();
  }

  @Override
  public NotificationResponseDto getById(long id) {
    NotificationAttemptEntity attempt = entityManager.find(NotificationAttemptEntity.class, id);
    if (attempt == null) {
      throw new EmptyResultDataAccessException(1);
    }
    return toResponse(attempt);
  }

  @Override
  public List<NotificationResponseDto> getHistory() {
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
  public NotificationResponseDto getLatest() {
    List<NotificationAttemptEntity> items = entityManager.createQuery(
        "select a from NotificationAttempt a order by a.id desc",
        NotificationAttemptEntity.class)
        .setMaxResults(1)
        .getResultList();
    return items.isEmpty() ? null : toResponse(items.get(0));
  }

  private NotificationResponseDto toResponse(NotificationAttemptEntity attempt) {
    return new NotificationResponseDto(
        attempt.getId(),
        attempt.getType(),
        attempt.getTarget(),
        attempt.getPayload(),
        attempt.getStatus(),
        attempt.getFailureCount(),
        attempt.getDispatchCount(),
        attempt.getBlocked(),
        attempt.getMessage(),
        attempt.getCreatedAt(),
        attempt.getUpdatedAt());
  }

  private String shorten(String value) {
    if (value == null || value.length() <= 255) {
      return value;
    }
    return value.substring(0, 255);
  }
}
