package com.roucoux.listo.infrastructure.auth;

import java.time.Instant;
import java.util.Objects;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.stereotype.Component;

@Component
class MemberSessions {

    private static final String COUNT = "select count(*) from spring_session where session_id = ?";

    private static final String COUNT_LIVE = COUNT + " and expiry_time > ?";

    private static final String DELETE_OTHERS =
            "delete from spring_session where principal_name = ? and session_id <> ?";

    private final JdbcOperations jdbc;

    MemberSessions(JdbcOperations jdbc) {
        this.jdbc = jdbc;
    }

    boolean isStored(String sessionId) {
        Integer stored = jdbc.queryForObject(COUNT, Integer.class, sessionId);
        return stored != null && stored > 0;
    }

    boolean isLive(String sessionId, Instant now) {
        Integer live = jdbc.queryForObject(COUNT_LIVE, Integer.class, sessionId, now.toEpochMilli());
        return live != null && live > 0;
    }

    void endOthers(String username, String keptSessionId) {
        jdbc.update(DELETE_OTHERS, username, Objects.toString(keptSessionId, ""));
    }
}
