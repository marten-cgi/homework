package com.example.homework.notification;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcNotificationAttemptRepository implements NotificationAttemptRepository {

  private static final Logger logger = LoggerFactory.getLogger(JdbcNotificationAttemptRepository.class);

  private final JdbcTemplate jdbcTemplate;
  private final RowMapper<LegacyNotificationResponse> rowMapper = new RowMapper<LegacyNotificationResponse>() {
    @Override
    public LegacyNotificationResponse mapRow(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
      LegacyNotificationResponse response = new LegacyNotificationResponse();
      response.setId(rs.getLong("id"));
      response.setType(rs.getString("tp"));
      response.setTarget(rs.getString("tgt"));
      response.setPayload(rs.getString("pld"));
      response.setStatus(rs.getString("st"));
      response.setFailureCount(rs.getInt("fc"));
      response.setDispatchCount(rs.getInt("dc"));
      response.setBlocked("Y".equals(rs.getString("bl")) ? "Y" : "N");
      response.setMessage(rs.getString("lm"));

      response.setCreatedAt(rs.getTimestamp("crt"));
      response.setUpdatedAt(rs.getTimestamp("upd"));
      return response;
    }
  };

  public JdbcNotificationAttemptRepository(JdbcTemplate jdbcTemplate) {
    this.jdbcTemplate = jdbcTemplate;
  }

  @Override
  public boolean isBlockedOrRateLimited(String target) {
    if (target != null && target.toLowerCase().contains("blocked")) {
      return true;
    }

    Integer recentCount = jdbcTemplate.queryForObject(
        "select count(*) "
            + "from ntf_tx "
            + "where tgt = ? "
            + "  and crt >= dateadd('minute', -1, current_timestamp)",
        Integer.class,
        target);
    return recentCount != null && recentCount.intValue() >= 3;
  }

  @Override
  public long openAttempt(final String type, final String target, final String payload) {
    final long id = getNextId();
    final int nextDispatchCount = getTotalDispatches() + 1;
    final int currentFailureCount = getGlobalFailureCount();
    final String blocked = (target != null && target.toLowerCase().contains("blocked")) ? "Y" : "N";
    final Timestamp now = new Timestamp(System.currentTimeMillis());

    jdbcTemplate.update(
        "insert into ntf_tx(id, tp, tgt, pld, st, fc, dc, bl, lm, crt, upd) "
            + "values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
        Long.valueOf(id),
        type,
        target,
        payload,
        "N",
        Integer.valueOf(currentFailureCount),
        Integer.valueOf(nextDispatchCount),
        blocked,
        "START",
        now,
        now);

    return id;
  }

  private long getNextId() {
    Long maxId = jdbcTemplate.queryForObject(
        "select coalesce(max(id), 0) from ntf_tx",
        Long.class);
    return (maxId == null ? 0L : maxId.longValue()) + 1L;
  }

  @Override
  public int getGlobalFailureCount() {
    List<Integer> results = jdbcTemplate.query(
        "select fc from ntf_tx order by id desc limit 1",
        new RowMapper<Integer>() {
          @Override
          public Integer mapRow(ResultSet resultSet, int rowNum) throws SQLException {
            return Integer.valueOf(resultSet.getInt(1));
          }
        });
    if (results.isEmpty()) {
      return 0;
    }
    return results.get(0).intValue();
  }

  @Override
  public void recordFailure(long id, String target, String error) {
    int nextFailureCount = getGlobalFailureCount() + 1;
    jdbcTemplate.update(
        "update ntf_tx set st = ?, fc = ?, lm = ?, upd = ? where id = ?",
        "E",
        Integer.valueOf(nextFailureCount),
        shorten(error),
        new Timestamp(System.currentTimeMillis()),
        Long.valueOf(id));
    logger.info("[DB AUDIT] Inserted failure record for {}: {}", target, error);
  }

  @Override
  public void resetFailures(long id) {
    jdbcTemplate.update(
        "update ntf_tx set st = ?, fc = ?, lm = ?, upd = ? where id = ?",
        "S",
        Integer.valueOf(0),
        "SENT",
        new Timestamp(System.currentTimeMillis()),
        Long.valueOf(id));
  }

  @Override
  public void recordUnsupportedType(long id, String type) {
    jdbcTemplate.update(
        "update ntf_tx set st = ?, lm = ?, upd = ? where id = ?",
        "U",
        shorten("Unsupported type: " + type),
        new Timestamp(System.currentTimeMillis()),
        Long.valueOf(id));
  }

  @Override
  public void markAsSkipped(long id, String message) {
    jdbcTemplate.update(
        "update ntf_tx set st = ?, lm = ?, upd = ? where id = ?",
        "R",
        shorten(message),
        new Timestamp(System.currentTimeMillis()),
        Long.valueOf(id));
  }

  private int getTotalDispatches() {
    Integer latestDispatchCount = jdbcTemplate.queryForObject(
        "select coalesce(max(dc), 0) from ntf_tx",
        Integer.class);
    if (latestDispatchCount == null) {
      return 0;
    }
    return latestDispatchCount.intValue();
  }

  @Override
  public LegacyNotificationResponse getById(long id) {
    return jdbcTemplate.queryForObject(
        "select * from ntf_tx where id = ?",
        rowMapper,
        Long.valueOf(id));
  }

  @Override
  public List<LegacyNotificationResponse> getHistory() {
    return jdbcTemplate.query(
        "select * from ntf_tx order by id desc limit 20",
        rowMapper);
  }

  @Override
  public LegacyNotificationResponse getLatest() {
    List<LegacyNotificationResponse> items = jdbcTemplate.query(
        "select * from ntf_tx order by id desc limit 1",
        rowMapper);
    if (items.isEmpty()) {
      return null;
    }
    return items.get(0);
  }

  private String shorten(String value) {
    if (value == null) {
      return null;
    }
    if (value.length() <= 255) {
      return value;
    }
    return value.substring(0, 255);
  }
}
