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
package com.lineward.aggregation.web;

import com.lineward.aggregation.FindingState;
import com.lineward.aggregation.FindingType;
import com.lineward.shared.Page;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * The reads behind M2's endpoints.
 *
 * <p>Package private and used only by the two controllers beside it, which is
 * the reason it is not an interface in the module root like {@code
 * IdentityLookup}. Those exist because another module has to ask M2 something;
 * this one is M2 answering for itself, and a public type would be an invitation
 * for a second caller to grow one (rule 11: public only what crosses a
 * boundary).
 *
 * <p><b>No transaction of its own.</b> The controller opens one through {@code
 * TenantTransactions}, because the tenant has to be declared on the connection
 * before any of this runs: without {@code app.current_org} these queries do not
 * return the wrong rows, they fail (ADR-011).
 *
 * <p><b>The filters are appended, the values are bound.</b> Every fragment
 * below is a literal in this file and no caller input reaches the string, which
 * is what makes a built query here a different thing from a concatenated one.
 */
final class AggregationReads {

    private final JdbcClient jdbc;

    AggregationReads(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Findings, newest last, filtered by what is asked.
     *
     * <p><b>There is no filter by application here, and that is a boundary and
     * not an oversight.</b> A finding row carries an account, an identity or an
     * entitlement, never an application: reaching one would mean joining {@code
     * entitlement}, which belongs to M4, and ADR-001 forbids M2 selecting from
     * another module's tables. A caller that wants one system's orphans asks
     * the accounts endpoint for that application and follows the ids.
     */
    Page<FindingView> findings(UUID orgId, FindingType type, FindingState state, UUID after, int size) {
        StringBuilder sql = new StringBuilder(
                """
                SELECT id, type, state, account_id, identity_id, entitlement_id,
                       first_detected_at, last_seen_at, resolved_at, resolution_note
                  FROM reconciliation_finding
                 WHERE org_id = :orgId
                """);
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("orgId", orgId);
        if (type != null) {
            sql.append("   AND type = :type\n");
            params.put("type", type.name());
        }
        if (state != null) {
            sql.append("   AND state = :state\n");
            params.put("state", state.name());
        }
        appendCursor(sql, params, after, size);

        List<FindingView> rows = jdbc.sql(sql.toString())
                .params(params)
                .query((rs, row) -> new FindingView(
                        rs.getObject("id", UUID.class),
                        FindingType.valueOf(rs.getString("type")),
                        FindingState.valueOf(rs.getString("state")),
                        rs.getObject("account_id", UUID.class),
                        rs.getObject("identity_id", UUID.class),
                        rs.getObject("entitlement_id", UUID.class),
                        instant(rs, "first_detected_at"),
                        instant(rs, "last_seen_at"),
                        instant(rs, "resolved_at"),
                        rs.getString("resolution_note")))
                .list();
        return Page.of(rows, size, finding -> finding.id().toString());
    }

    /**
     * Accounts, newest last, filtered by what is asked.
     *
     * @param correlated null asks for all of them, true for the ones that
     *     belong to somebody and false for the orphans. Three answers and not
     *     two, because "no filter" and "uncorrelated" are different questions
     *     and a boolean that defaulted to false would silently answer the
     *     second when the caller asked the first
     */
    Page<AccountView> accounts(UUID orgId, UUID applicationId, Boolean correlated, UUID after, int size) {
        StringBuilder sql = new StringBuilder(ACCOUNT_COLUMNS + " WHERE org_id = :orgId\n");
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("orgId", orgId);
        if (applicationId != null) {
            sql.append("   AND application_id = :applicationId\n");
            params.put("applicationId", applicationId);
        }
        if (correlated != null) {
            sql.append(correlated ? "   AND identity_id IS NOT NULL\n" : "   AND identity_id IS NULL\n");
        }
        appendCursor(sql, params, after, size);

        List<AccountView> rows =
                jdbc.sql(sql.toString()).params(params).query(AggregationReads::account).list();
        return Page.of(rows, size, view -> view.id().toString());
    }

    Optional<AccountView> account(UUID orgId, UUID accountId) {
        return jdbc.sql(ACCOUNT_COLUMNS + " WHERE org_id = :orgId AND id = :accountId")
                .param("orgId", orgId)
                .param("accountId", accountId)
                .query(AggregationReads::account)
                .optional();
    }

    private static final String ACCOUNT_COLUMNS =
            """
            SELECT id, application_id, native_id, username, email, display_name, status,
                   last_activity_at, identity_id, correlation_method, correlated_at,
                   first_seen_at, last_seen_at
              FROM account
            """;

    /**
     * The cursor and the limit, which are one decision and so are written once.
     *
     * <p>{@code id > :after} and not an offset, because the tables this reads
     * are written by aggregation runs while somebody is paging through them:
     * an offset would skip rows and repeat rows, and nobody would know which.
     * The ids are {@code uuidv7}, so ordering by them is ordering by when the
     * row appeared.
     *
     * <p>One row more than asked for is fetched, which is how the page knows
     * whether there is a next one. {@link Page#of} drops it again.
     */
    private static void appendCursor(StringBuilder sql, Map<String, Object> params, UUID after, int size) {
        if (after != null) {
            sql.append("   AND id > :after\n");
            params.put("after", after);
        }
        sql.append(" ORDER BY id\n LIMIT :limit");
        params.put("limit", size + 1);
    }

    private static AccountView account(ResultSet rs, int row) throws SQLException {
        return new AccountView(
                rs.getObject("id", UUID.class),
                rs.getObject("application_id", UUID.class),
                rs.getString("native_id"),
                rs.getString("username"),
                rs.getString("email"),
                rs.getString("display_name"),
                rs.getString("status"),
                instant(rs, "last_activity_at"),
                rs.getObject("identity_id", UUID.class),
                rs.getString("correlation_method"),
                instant(rs, "correlated_at"),
                instant(rs, "first_seen_at"),
                instant(rs, "last_seen_at"));
    }

    /**
     * Reads a {@code timestamptz} as an instant, keeping null as null.
     *
     * <p>{@code OffsetDateTime} and not {@code Timestamp}: the latter is read
     * through the JVM's default time zone, so the same row would come back as
     * a different moment on a machine configured differently.
     */
    private static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }
}
