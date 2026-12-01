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
package com.lineward.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.security.KeyPair;
import java.time.Duration;
import org.junit.jupiter.api.DisplayNameGeneration;
import org.junit.jupiter.api.DisplayNameGenerator;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Nobody reads the governance state without a token the realm issued for it.
 *
 * <p><b>Against the real server and the real filter chain.</b> The application
 * runs on a port, the calls below are HTTP, and the only thing replaced is
 * where the signing key comes from: there is no Keycloak here to fetch a key
 * set from, so the decoder is built over a key pair this test generated. Every
 * other check is the shipped one, because {@link
 * ApiSecurityConfiguration#validators} is called by both.
 *
 * <p><b>Each refusal is a different way in, and they are tested separately on
 * purpose.</b> A single "bad token is refused" test would pass with two of the
 * three checks deleted, and the one most likely to be deleted is the audience:
 * it is the one whose absence looks like nothing is wrong, because every token
 * the realm issues to anybody would still be accepted.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestRealm.Decoder.class)
@Testcontainers
@DisplayNameGeneration(DisplayNameGenerator.ReplaceUnderscores.class)
class ApiSecurityTests {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:18.6").withInitScript("db/test-roles.sql");

    @DynamicPropertySource
    static void pointAtTheContainer(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.flyway.url", POSTGRES::getJdbcUrl);
    }

    private static final String ISSUER = TestRealm.ISSUER;
    private static final String AUDIENCE = TestRealm.AUDIENCE;
    private static final String READ_SCOPE = TestRealm.READ_SCOPE;
    private static final KeyPair REALM_KEY = TestRealm.KEY;

    /** Somebody else's key, which is what forging a token looks like. */
    private static final KeyPair OTHER_KEY = TestRealm.generateKey();

    @LocalServerPort
    private int port;

    @Test
    void refuses_a_call_that_brings_no_token() {
        assertThat(status("/api/v1/findings", null)).isEqualTo(401);
    }

    @Test
    void refuses_a_token_this_realm_did_not_sign() {
        String forged = token(OTHER_KEY, ISSUER, AUDIENCE, READ_SCOPE, Duration.ofMinutes(5));

        assertThat(status("/api/v1/findings", forged)).isEqualTo(401);
    }

    @Test
    void refuses_a_token_minted_by_another_issuer() {
        String elsewhere = token(REALM_KEY, "https://idp.example/realms/other", AUDIENCE, READ_SCOPE, Duration.ofMinutes(5));

        assertThat(status("/api/v1/findings", elsewhere)).isEqualTo(401);
    }

    /**
     * The check that is easy to leave out, and the reason it is not.
     *
     * <p>This token is real. The realm signed it, it has not expired and it
     * carries the scope. It was simply issued to a different application behind
     * the same realm, which is what every service account of every other system
     * in the organization holds. Without the audience check, any one of them
     * reads every account Lineward governs.
     */
    @Test
    void refuses_a_valid_token_that_was_addressed_to_another_application() {
        String forSomebodyElse = token(REALM_KEY, ISSUER, "payroll-api", READ_SCOPE, Duration.ofMinutes(5));

        assertThat(status("/api/v1/findings", forSomebodyElse)).isEqualTo(401);
    }

    @Test
    void refuses_a_token_that_has_expired() {
        String expired = token(REALM_KEY, ISSUER, AUDIENCE, READ_SCOPE, Duration.ofMinutes(-5));

        assertThat(status("/api/v1/findings", expired)).isEqualTo(401);
    }

    /**
     * 403 and not 401, and the difference is the whole point of the two checks.
     *
     * <p>Lineward knows who this is: the token is valid and addressed here.
     * What it does not have is permission to read, so the answer is "not you"
     * and not "who are you".
     */
    @Test
    void refuses_a_token_that_carries_no_read_scope() {
        String withoutScope = token(REALM_KEY, ISSUER, AUDIENCE, "openid profile", Duration.ofMinutes(5));

        assertThat(status("/api/v1/findings", withoutScope)).isEqualTo(403);
    }

    /**
     * Deny by default, watched.
     *
     * <p>The caller holds a perfectly good token and the path is not named in
     * the filter chain, so it is refused. That is the property worth a test: a
     * path nobody thought about is closed, which is what makes adding an
     * endpoint next month safe. {@code /actuator/info} is the example because
     * {@code application.yaml} exposes it, which is as close as this
     * application has to a path somebody might assume is open.
     */
    @Test
    void refuses_a_path_that_was_never_opened_even_to_a_good_token() {
        String good = token(REALM_KEY, ISSUER, AUDIENCE, READ_SCOPE, Duration.ofMinutes(5));

        assertThat(status("/actuator/info", good)).isEqualTo(403);
    }

    @Test
    void refuses_a_path_that_was_never_opened_to_a_caller_with_no_token_at_all() {
        assertThat(status("/actuator/info", null)).isEqualTo(401);
    }

    /**
     * A 404 stays a 404, which is what the ERROR dispatch rule is for.
     *
     * <p>The path is under {@code /api/}, so the caller is authorized and then
     * finds nothing. Rendering that answer is a second dispatch through the
     * same chain, and before the rule existed it came back as a 401: a caller
     * holding a valid token was told to authenticate, for a URL they had simply
     * mistyped.
     */
    @Test
    void answers_a_mistyped_endpoint_with_not_found_and_not_with_a_refusal() {
        String good = token(REALM_KEY, ISSUER, AUDIENCE, READ_SCOPE, Duration.ofMinutes(5));

        assertThat(status("/api/v1/findnigs", good)).isEqualTo(404);
    }

    @Test
    void serves_the_findings_to_a_token_the_realm_issued_for_this_api() {
        String good = token(REALM_KEY, ISSUER, AUDIENCE, READ_SCOPE, Duration.ofMinutes(5));

        assertThat(status("/api/v1/findings", good)).isEqualTo(200);
        assertThat(status("/api/v1/identities", good)).isEqualTo(200);
        assertThat(status("/api/v1/accounts", good)).isEqualTo(200);
        assertThat(status("/api/v1/applications", good)).isEqualTo(200);
    }

    /**
     * The configuration refuses to be incomplete, which is what keeps a check
     * from going missing quietly.
     *
     * <p>An installation that forgot the audience would otherwise start, serve
     * requests and accept every token the realm ever issued to anybody, and
     * nothing in the logs would say so. Refusing to build the properties turns
     * that into a start-up failure with the name of the missing setting in it.
     */
    @Nested
    class The_configuration {

        @Test
        void refuses_an_issuer_nobody_configured() {
            assertThatThrownBy(() -> new ApiSecurityProperties(null, AUDIENCE, READ_SCOPE))
                    .hasMessageContaining("lineward.api.security.issuer-uri");
        }

        @Test
        void refuses_an_audience_nobody_configured() {
            assertThatThrownBy(() -> new ApiSecurityProperties(ISSUER, "  ", READ_SCOPE))
                    .hasMessageContaining("lineward.api.security.audience");
        }

        @Test
        void refuses_a_read_scope_nobody_configured() {
            assertThatThrownBy(() -> new ApiSecurityProperties(ISSUER, AUDIENCE, null))
                    .hasMessageContaining("lineward.api.security.read-scope");
        }
    }

    /** The status of one call, with the token if there is one, and no exception for a refusal. */
    private int status(String path, String token) {
        RestClient.RequestHeadersSpec<?> request =
                RestClient.create().get().uri("http://localhost:" + port + path);
        if (token != null) {
            request = request.header("Authorization", "Bearer " + token);
        }
        return request.exchange((outgoing, response) -> response.getStatusCode().value());
    }

    /** A signed token, exactly as wrong as the caller asked for. */
    private static String token(KeyPair key, String issuer, String audience, String scope, Duration validFor) {
        return TestRealm.token(key, issuer, audience, scope, validFor);
    }
}
