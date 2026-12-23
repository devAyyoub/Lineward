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
package com.lineward;

import static org.assertj.core.api.Assertions.assertThat;

import tools.jackson.databind.JsonNode;
import com.lineward.shared.TenantProperties;
import com.lineward.shared.TenantTransactions;
import com.lineward.shared.TestRealm;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayNameGeneration;
import org.junit.jupiter.api.DisplayNameGenerator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * What the query API actually serves, over HTTP, to a caller holding a token.
 *
 * <p>{@code ApiSecurityTests} proves nobody gets in. This proves that what the
 * ones who do get in receive is the governance state and not a plausible shape:
 * the filters select, the cursor walks the whole list exactly once, and a
 * finding arrives carrying the subject its type is about.
 *
 * <p><b>The rows are written here rather than produced by a run.</b> How an
 * account comes to exist is {@code AccountAggregationTests} and how a finding
 * comes to exist is {@code ReconciliationTests}, both already against this
 * schema. What a read needs is a starting state it controls, and producing one
 * through an aggregation and a reconciliation would make these tests assert
 * those instead of the reads.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestRealm.Decoder.class)
@Testcontainers
@DisplayNameGeneration(DisplayNameGenerator.ReplaceUnderscores.class)
class QueryApiTests {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:18.6").withInitScript("db/test-roles.sql");

    @DynamicPropertySource
    static void pointAtTheContainer(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.flyway.url", POSTGRES::getJdbcUrl);
    }

    @LocalServerPort
    private int port;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private TenantTransactions tenants;

    @Autowired
    private TenantProperties tenant;

    private UUID intranet;
    private UUID alice;
    private UUID bob;
    private UUID aliceAccount;
    private UUID nobodysAccount;
    private UUID employeeGroup;

    /**
     * One controlled population, rewritten before each test.
     *
     * <p>Deleting first and in this order, because {@code
     * reconciliation_finding.account_id} cascades: emptying {@code account}
     * first would take the findings with it and a test could pass by asserting
     * on an empty list.
     */
    @BeforeEach
    void seed() {
        tenants.runInTenant(tenant.orgId(), () -> {
            jdbc.sql("DELETE FROM reconciliation_finding").update();
            jdbc.sql("DELETE FROM account").update();
            jdbc.sql("DELETE FROM identity").update();

            intranet = jdbc.sql("SELECT id FROM application WHERE code = 'intranet'")
                    .query(UUID.class)
                    .single();
            employeeGroup = jdbc.sql("SELECT id FROM entitlement WHERE application_id = :app LIMIT 1")
                    .param("app", intranet)
                    .query(UUID.class)
                    .single();

            alice = identity("Alice Mwangi", "ACTIVE", "Engineering");
            bob = identity("Bob Oduya", "TERMINATED", "Finance");

            aliceAccount = account("amwangi", alice);
            nobodysAccount = account("legacy-batch", null);

            finding("ORPHAN_ACCOUNT", "OPEN", nobodysAccount, null, null);
            finding("DORMANT_ACCOUNT", "ACCEPTED_EXCEPTION", aliceAccount, null, null);
            finding("DRIFT_UNEXPECTED_GRANT", "OPEN", null, bob, employeeGroup);
        });
    }

    @Test
    void serves_every_finding_with_the_subject_its_type_carries() {
        JsonNode page = get("/api/v1/findings");

        assertThat(page.get("items")).hasSize(3);
        assertThat(page.get("next").isNull()).isTrue();

        JsonNode drift = itemWhere(page, "type", "DRIFT_UNEXPECTED_GRANT");
        assertThat(drift.get("identityId").asString()).isEqualTo(bob.toString());
        assertThat(drift.get("entitlementId").asString()).isEqualTo(employeeGroup.toString());
        assertThat(drift.get("accountId").isNull())
                .as("a drift finding is about a pair and names no account")
                .isTrue();

        JsonNode orphan = itemWhere(page, "type", "ORPHAN_ACCOUNT");
        assertThat(orphan.get("accountId").asString()).isEqualTo(nobodysAccount.toString());
        assertThat(orphan.get("firstDetectedAt").asString()).isNotBlank();
    }

    @Test
    void filters_the_findings_by_type() {
        JsonNode page = get("/api/v1/findings?type=ORPHAN_ACCOUNT");

        assertThat(page.get("items")).hasSize(1);
        assertThat(page.get("items").get(0).get("accountId").asString()).isEqualTo(nobodysAccount.toString());
    }

    /**
     * The accepted exception is reachable, which is the point of not defaulting
     * the state filter to OPEN: a reviewer who wants to know what has been
     * waved through can ask, and one who asks for everything gets it.
     */
    @Test
    void filters_the_findings_by_state() {
        JsonNode open = get("/api/v1/findings?state=OPEN");
        JsonNode accepted = get("/api/v1/findings?state=ACCEPTED_EXCEPTION");

        assertThat(open.get("items")).hasSize(2);
        assertThat(accepted.get("items")).hasSize(1);
        assertThat(accepted.get("items").get(0).get("type").asString()).isEqualTo("DORMANT_ACCOUNT");
    }

    @Test
    void serves_the_accounts_nobody_owns_in_one_system() {
        JsonNode page = get("/api/v1/accounts?application=" + intranet + "&correlated=false");

        assertThat(page.get("items")).hasSize(1);
        JsonNode orphan = page.get("items").get(0);
        assertThat(orphan.get("nativeId").asString()).isEqualTo("legacy-batch");
        assertThat(orphan.get("identityId").isNull())
                .as("an account with no identity is the orphan, and that is the answer rather than a gap")
                .isTrue();
    }

    @Test
    void serves_the_accounts_that_do_belong_to_somebody() {
        JsonNode page = get("/api/v1/accounts?correlated=true");

        assertThat(page.get("items")).hasSize(1);
        assertThat(page.get("items").get(0).get("identityId").asString()).isEqualTo(alice.toString());
        assertThat(page.get("items").get(0).get("correlationMethod").asString()).isEqualTo("RULE");
    }

    /**
     * The cursor walks the list once, and that is the property worth proving.
     *
     * <p>A page at a time, following {@code next} until it is null, has to
     * produce exactly the ids of one unpaged read, in the same order: an
     * off-by-one in the cursor shows up as a repeat or as a row nobody ever
     * sees, and the second kind is the one an auditor would never catch.
     */
    @Test
    void walks_every_account_once_when_followed_one_page_at_a_time() {
        List<String> inOneGo = idsOf(get("/api/v1/accounts"));

        List<String> walked = new ArrayList<>();
        String after = null;
        int pages = 0;
        for (int guard = 0; guard < 10; guard++) {
            JsonNode page = get("/api/v1/accounts?size=1" + (after == null ? "" : "&after=" + after));
            pages++;
            assertThat(page.get("items").size())
                    .as("a page never holds more than the caller asked for")
                    .isLessThanOrEqualTo(1);
            walked.addAll(idsOf(page));
            if (page.get("next").isNull()) {
                after = null;
                break;
            }
            after = page.get("next").asString();
        }

        assertThat(after).as("the walk ended on a page that said it was the last").isNull();
        assertThat(walked).isEqualTo(inOneGo).doesNotHaveDuplicates();
        assertThat(pages)
                .as("one row a page means one page a row, and a walk that took fewer "
                        + "pages than there are rows was handed rows it did not ask for")
                .isEqualTo(inOneGo.size());
    }

    @Test
    void says_nothing_follows_the_last_page() {
        JsonNode full = get("/api/v1/accounts?size=50");

        assertThat(full.get("items")).hasSize(2);
        assertThat(full.get("next").isNull())
                .as("the end of a read is the absent cursor and never an empty page")
                .isTrue();
    }

    @Test
    void serves_an_identity_with_the_name_the_access_rules_are_not_allowed_to_read() {
        JsonNode person = get("/api/v1/identities/" + alice);

        assertThat(person.get("displayName").asString()).isEqualTo("Alice Mwangi");
        assertThat(person.get("status").asString()).isEqualTo("ACTIVE");
        assertThat(person.get("department").asString()).isEqualTo("Engineering");
    }

    /**
     * The leavers are reachable, which is what the platform is for.
     */
    @Test
    void filters_the_identities_by_status() {
        JsonNode terminated = get("/api/v1/identities?status=TERMINATED");

        assertThat(terminated.get("items")).hasSize(1);
        assertThat(terminated.get("items").get(0).get("displayName").asString()).isEqualTo("Bob Oduya");
    }

    @Test
    void answers_not_found_for_an_identity_this_organization_does_not_have() {
        assertThat(statusOf("/api/v1/identities/" + UUID.randomUUID())).isEqualTo(404);
        assertThat(statusOf("/api/v1/accounts/" + UUID.randomUUID())).isEqualTo(404);
    }

    @Test
    void serves_the_systems_the_installation_governs() {
        JsonNode applications = get("/api/v1/applications");

        assertThat(applications.isArray()).isTrue();
        List<String> codes = new ArrayList<>();
        applications.forEach(each -> codes.add(each.get("code").asString()));
        assertThat(codes).contains("intranet", "corporate-directory").isSorted();
        assertThat(itemWhere(applications, "code", "intranet").get("connectorType").asString())
                .isEqualTo("KEYCLOAK");
    }

    private UUID identity(String name, String status, String department) {
        return jdbc.sql(
                        """
                        INSERT INTO identity (org_id, type, status, source_system_id, display_name, department)
                        VALUES (:org, 'HUMAN', :status, (SELECT id FROM source_system WHERE code = 'hr'), :name, :department)
                        RETURNING id
                        """)
                .param("org", tenant.orgId())
                .param("status", status)
                .param("name", name)
                .param("department", department)
                .query(UUID.class)
                .single();
    }

    /**
     * One account, correlated or not.
     *
     * <p>The three correlation columns are decided here and not with a {@code
     * CASE} in the statement, because PostgreSQL cannot infer the type of a
     * parameter that appears only inside one and refuses to prepare it. The
     * constraint {@code account_correlation_complete_check} is why they move
     * together: an account that names an identity has to say how and when.
     */
    private UUID account(String nativeId, UUID identityId) {
        return jdbc.sql(
                        """
                        INSERT INTO account (org_id, application_id, native_id, username, status,
                                             identity_id, correlation_method, correlated_at)
                        VALUES (:org, :app, :nativeId, :nativeId, 'ACTIVE', :identityId, :method, :correlatedAt)
                        RETURNING id
                        """)
                .param("org", tenant.orgId())
                .param("app", intranet)
                .param("nativeId", nativeId)
                .param("identityId", identityId)
                .param("method", identityId == null ? null : "RULE")
                .param("correlatedAt", identityId == null ? null : OffsetDateTime.now())
                .query(UUID.class)
                .single();
    }

    private void finding(String type, String state, UUID accountId, UUID identityId, UUID entitlementId) {
        jdbc.sql(
                        """
                        INSERT INTO reconciliation_finding (org_id, type, state, account_id, identity_id,
                                                            entitlement_id, resolved_at)
                        VALUES (:org, :type, :state, :accountId, :identityId, :entitlementId, :resolvedAt)
                        """)
                .param("org", tenant.orgId())
                .param("type", type)
                .param("state", state)
                .param("resolvedAt", "OPEN".equals(state) ? null : OffsetDateTime.now())
                .param("accountId", accountId)
                .param("identityId", identityId)
                .param("entitlementId", entitlementId)
                .update();
    }

    private JsonNode get(String path) {
        return RestClient.create()
                .get()
                .uri("http://localhost:" + port + path)
                .header("Authorization", "Bearer " + TestRealm.goodToken())
                .retrieve()
                .body(JsonNode.class);
    }

    private int statusOf(String path) {
        return RestClient.create()
                .get()
                .uri("http://localhost:" + port + path)
                .header("Authorization", "Bearer " + TestRealm.goodToken())
                .exchange((request, response) -> response.getStatusCode().value());
    }

    private static JsonNode itemWhere(JsonNode page, String field, String value) {
        JsonNode items = page.has("items") ? page.get("items") : page;
        for (JsonNode item : items) {
            if (value.equals(item.get(field).asString())) {
                return item;
            }
        }
        throw new AssertionError("no item with " + field + " = " + value + " in " + page);
    }

    private static List<String> idsOf(JsonNode page) {
        List<String> ids = new ArrayList<>();
        page.get("items").forEach(item -> ids.add(item.get("id").asString()));
        return ids;
    }
}
