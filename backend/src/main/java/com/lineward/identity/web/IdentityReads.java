/*
 * Copyright 2026 Ayyoub Amjahed Abed
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.lineward.identity.web;

import com.lineward.identity.IdentityStatus;
import com.lineward.shared.Page;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * The reads behind M1's endpoints.
 *
 * <p>Separate from {@code JdbcIdentityLookup} rather than added to it, and the
 * reason is in that class's own contract: it is the projection other modules
 * decide access with, and it says so by having no list, no search and no name.
 * Growing a list onto it would turn the door other modules come through into a
 * repository, which is the thing ADR-001 is trying to prevent.
 *
 * <p>No transaction of its own: the controller declares the tenant first, and
 * without it these queries fail rather than returning the wrong rows (ADR-011).
 */
final class IdentityReads {

    private final JdbcClient jdbc;

    IdentityReads(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    Page<IdentityView> identities(UUID orgId, IdentityStatus status, String department, UUID after, int size) {
        StringBuilder sql = new StringBuilder(COLUMNS + " WHERE org_id = :orgId\n");
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("orgId", orgId);
        if (status != null) {
            sql.append("   AND status = :status\n");
            params.put("status", status.name());
        }
        if (department != null) {
            sql.append("   AND department = :department\n");
            params.put("department", department);
        }
        if (after != null) {
            sql.append("   AND id > :after\n");
            params.put("after", after);
        }
        sql.append(" ORDER BY id\n LIMIT :limit");
        params.put("limit", size + 1);

        List<IdentityView> rows =
                jdbc.sql(sql.toString()).params(params).query(IdentityReads::identity).list();
        return Page.of(rows, size, view -> view.id().toString());
    }

    Optional<IdentityView> identity(UUID orgId, UUID identityId) {
        return jdbc.sql(COLUMNS + " WHERE org_id = :orgId AND id = :identityId")
                .param("orgId", orgId)
                .param("identityId", identityId)
                .query(IdentityReads::identity)
                .optional();
    }

    private static final String COLUMNS =
            """
            SELECT id, type, status, display_name, email, department, job_title,
                   location, cost_center, employment_type, hire_date, termination_date
              FROM identity
            """;

    private static IdentityView identity(ResultSet rs, int row) throws SQLException {
        return new IdentityView(
                rs.getObject("id", UUID.class),
                rs.getString("type"),
                IdentityStatus.valueOf(rs.getString("status")),
                rs.getString("display_name"),
                rs.getString("email"),
                rs.getString("department"),
                rs.getString("job_title"),
                rs.getString("location"),
                rs.getString("cost_center"),
                rs.getString("employment_type"),
                date(rs, "hire_date"),
                date(rs, "termination_date"));
    }

    /** Reads a {@code date} as a local date, keeping null as null. */
    private static LocalDate date(ResultSet rs, String column) throws SQLException {
        Date value = rs.getDate(column);
        return value == null ? null : value.toLocalDate();
    }
}
