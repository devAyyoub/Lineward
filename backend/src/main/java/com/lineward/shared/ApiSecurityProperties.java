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

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Who Lineward believes about identity, and what it demands of a caller.
 *
 * <p>Three values, and none of them has a default that would work anywhere.
 * That is deliberate: every one of them is a thing a misconfiguration could
 * leave open, and a property with a plausible default is a property nobody
 * notices is wrong. The application refuses to start rather than serve the
 * access of an organization to whoever asks.
 *
 * @param issuerUri  the Keycloak realm whose tokens this installation accepts,
 *                   which is also where the decoder fetches the signing keys
 *                   from. Lineward is not an identity provider (section 2.3):
 *                   it never sees a password, never issues a token and holds no
 *                   user store
 * @param audience   what a token has to be addressed to. <b>The value that
 *                   stops the realm's other clients reading this API.</b> A
 *                   realm mints tokens for every application behind it, so
 *                   validating only the issuer would mean that any token from
 *                   any of them opens the one endpoint that lists who has
 *                   access to what
 * @param readScope  the scope a token has to carry to read anything. Separate
 *                   from the audience because they answer different questions:
 *                   the audience is who the token is for, the scope is what it
 *                   was given permission to do
 */
@ConfigurationProperties(prefix = "lineward.api.security")
public record ApiSecurityProperties(String issuerUri, String audience, String readScope) {

    public ApiSecurityProperties {
        require(issuerUri, "lineward.api.security.issuer-uri");
        require(audience, "lineward.api.security.audience");
        require(readScope, "lineward.api.security.read-scope");
    }

    private static void require(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    name + " is required: Lineward will not serve an API it cannot authenticate callers for");
        }
    }
}
