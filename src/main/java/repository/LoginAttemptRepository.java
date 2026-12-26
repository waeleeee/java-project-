package repository;

import jakarta.persistence.Query;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import security.LoginAttemptPolicy;
import security.LoginAttemptPolicy.State;
import util.Db;

public class LoginAttemptRepository {
    public boolean isLocked(String usernameKey, String remoteAddress) {
        Number result = (Number) Db.em().createNativeQuery("SELECT COUNT(*) FROM login_attempts "
                        + "WHERE locked_until > LOCALTIMESTAMP "
                        + "AND username_key = :usernameKey AND remote_address = :remoteAddress")
                .setParameter("usernameKey", usernameKey)
                .setParameter("remoteAddress", remoteAddress)
                .getSingleResult();
        return result.longValue() > 0;
    }

    public void recordFailure(String usernameKey, String remoteAddress) {
        LocalDateTime now = databaseTime();
        Db.em().createNativeQuery("INSERT INTO login_attempts "
                        + "(username_key, remote_address, failed_attempts, window_started_at, created_at, updated_at) "
                        + "VALUES (:usernameKey, :remoteAddress, 0, :now, :now, :now) "
                        + "ON CONFLICT (username_key, remote_address) DO NOTHING")
                .setParameter("usernameKey", usernameKey)
                .setParameter("remoteAddress", remoteAddress)
                .setParameter("now", now)
                .executeUpdate();

        Object[] row = (Object[]) Db.em().createNativeQuery("SELECT failed_attempts, window_started_at, locked_until "
                        + "FROM login_attempts WHERE username_key = :usernameKey AND remote_address = :remoteAddress "
                        + "FOR UPDATE")
                .setParameter("usernameKey", usernameKey)
                .setParameter("remoteAddress", remoteAddress)
                .getSingleResult();
        State current = new State(((Number) row[0]).intValue(), toLocalDateTime(row[1]),
                row[2] == null ? null : toLocalDateTime(row[2]));
        State next = LoginAttemptPolicy.afterFailure(current, now);
        Query update = Db.em().createNativeQuery("UPDATE login_attempts SET failed_attempts = :failures, "
                        + "window_started_at = :windowStartedAt, locked_until = :lockedUntil, updated_at = :now "
                        + "WHERE username_key = :usernameKey AND remote_address = :remoteAddress")
                .setParameter("failures", next.failures())
                .setParameter("windowStartedAt", next.windowStartedAt())
                .setParameter("lockedUntil", next.lockedUntil())
                .setParameter("now", now)
                .setParameter("usernameKey", usernameKey)
                .setParameter("remoteAddress", remoteAddress);
        update.executeUpdate();
    }

    public void clear(String usernameKey, String remoteAddress) {
        Db.em().createNativeQuery("DELETE FROM login_attempts "
                        + "WHERE username_key = :usernameKey AND remote_address = :remoteAddress")
                .setParameter("usernameKey", usernameKey)
                .setParameter("remoteAddress", remoteAddress)
                .executeUpdate();
    }

    private LocalDateTime databaseTime() {
        Object now = Db.em().createNativeQuery("SELECT LOCALTIMESTAMP").getSingleResult();
        return toLocalDateTime(now);
    }

    private static LocalDateTime toLocalDateTime(Object value) {
        if (value instanceof LocalDateTime dateTime) {
            return dateTime;
        }
        if (value instanceof Timestamp timestamp) {
            return timestamp.toLocalDateTime();
        }
        throw new IllegalStateException("Unexpected timestamp type: " + value.getClass().getName());
    }
}
