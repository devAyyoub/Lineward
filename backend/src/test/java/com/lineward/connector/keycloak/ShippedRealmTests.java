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
package com.lineward.connector.keycloak;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayNameGeneration;
import org.junit.jupiter.api.DisplayNameGenerator;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Two things about the shipped realm file that Keycloak refuses to start over,
 * checked in a second instead of in three minutes.
 *
 * <p><b>Why this is worth its own test.</b> Both failures below were met on
 * 2026-12-01 while adding the query API's client, and both present identically:
 * the container never serves the realm, the wait strategy times out after three
 * minutes, and the message is "container startup failed". The cause is in the
 * container's log, which nobody reads first. One of them was a description one
 * character too long.
 *
 * <p>It reads the file from {@code infra/} rather than a copy, for the reason
 * {@code KeycloakConnectorIntegrationTests} gives about the same file: a test
 * over its own fixture would pass while the shipped one was broken.
 */
@DisplayNameGeneration(DisplayNameGenerator.ReplaceUnderscores.class)
class ShippedRealmTests {

    /** Relative to the backend module, which is where Maven puts the working directory. */
    private static final Path REALM_FILE = Path.of("../infra/keycloak/import/lineward-realm.json");

    private static final Path COMPOSE_FILE = Path.of("../infra/docker-compose.yml");

    /**
     * What Keycloak's own schema allows, which is {@code varchar(255)} on
     * {@code CLIENT.DESCRIPTION} and on the client scope's. Measured against
     * 26.7.5 by watching the import fail with "Value too long for column
     * DESCRIPTION CHARACTER VARYING(255)", and not read from a document.
     */
    private static final int LONGEST_DESCRIPTION = 255;

    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([A-Z0-9_]+)}");

    private static final JsonNode REALM = parse(REALM_FILE);

    /**
     * Guards the guard. A path that no longer resolves would leave every
     * assertion below iterating an empty list and passing.
     */
    @Test
    void finds_the_shipped_realm_and_the_compose_file_that_fills_it_in() {
        assertThat(REALM_FILE).isRegularFile();
        assertThat(COMPOSE_FILE).isRegularFile();
        assertThat(describedNodes())
                .as("the realm has carried described clients since KAN-7")
                .isNotEmpty();
    }

    @Test
    void describes_nothing_at_greater_length_than_keycloak_will_store() {
        List<String> tooLong = describedNodes().stream()
                .filter(each -> each.description().length() > LONGEST_DESCRIPTION)
                .map(each -> "%s (%d characters)".formatted(each.name(), each.description().length()))
                .toList();

        assertThat(tooLong)
                .as("Keycloak refuses to start on one character too many, and says so only in the container log")
                .isEmpty();
    }

    /**
     * Every secret the realm names is one the compose file supplies.
     *
     * <p>The file holds no secret, only the name of the variable Keycloak
     * substitutes at import time, which is the control {@code
     * KeycloakConnectorIntegrationTests} exercises. The other half of that
     * arrangement is that an unresolved name stops the server, so adding a
     * client without adding its variable breaks every environment at once.
     */
    @Test
    void names_no_variable_that_nothing_supplies() {
        String compose = read(COMPOSE_FILE);

        Set<String> unsupplied = new LinkedHashSet<>();
        Matcher placeholders = PLACEHOLDER.matcher(read(REALM_FILE));
        while (placeholders.find()) {
            String variable = placeholders.group(1);
            if (!compose.contains(variable + ":")) {
                unsupplied.add(variable);
            }
        }

        assertThat(unsupplied)
                .as("the realm asks for these and infra/docker-compose.yml passes none of them to Keycloak")
                .isEmpty();
    }

    /** One thing in the realm file that carries a description, named as a reader would name it. */
    private record Described(String name, String description) {}

    private static List<Described> describedNodes() {
        List<Described> described = new ArrayList<>();
        collect(REALM.path("clients"), "clientId", described);
        collect(REALM.path("clientScopes"), "name", described);
        return described;
    }

    private static void collect(JsonNode nodes, String nameField, List<Described> into) {
        for (JsonNode node : nodes) {
            JsonNode description = node.get("description");
            if (description != null && !description.isNull()) {
                into.add(new Described(node.path(nameField).asString(), description.asString()));
            }
        }
    }

    private static JsonNode parse(Path file) {
        return JsonMapper.builder().build().readTree(read(file));
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException unreadable) {
            throw new UncheckedIOException("could not read " + file.toAbsolutePath(), unreadable);
        }
    }
}
