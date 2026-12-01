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

import jakarta.servlet.DispatcherType;
import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtDecoders;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.SupplierJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * The one place a caller gets past, and there is no way round it.
 *
 * <p><b>Why this exists at all.</b> KAN-12 writes down who has access to what
 * and which of it nobody can account for, and this API is what serves that.
 * Both halves of M2 say in their own configuration that an unauthenticated
 * endpoint over this data would be worse than no endpoint, and they were right:
 * the list of every orphan account in an organization is a shopping list.
 *
 * <p><b>Lineward is not an identity provider</b> (section 2.3). It never sees a
 * password, never issues a token and has no user store. It is a resource
 * server: it validates a token somebody else minted, and everything it believes
 * about who is calling comes from that token's signature.
 *
 * <p><b>Three checks, and each one is a different way in.</b>
 * <ol>
 * <li><b>Signature and issuer</b>, which is the decoder's job: a token this
 * realm did not sign is not a token.
 * <li><b>Audience</b>, which is {@link AudienceValidator} below and is the
 * check that is easy to leave out. A realm mints tokens for every application
 * behind it, so a valid signature from the right issuer proves the caller is
 * somebody in this organization and proves nothing about whether they were
 * meant to call this. Without it, the credential of any client of the realm
 * reads every account in the platform.
 * <li><b>Scope</b>, in the chain below: being addressed to this API is not the
 * same as having been given permission to read it.
 * </ol>
 *
 * <p><b>Deny by default, and that is the line that matters most here.</b>
 * Everything that is not an {@code /api/} path is refused rather than
 * permitted, so an endpoint somebody adds next month is closed until a line
 * here opens it. The alternative, permitting what is not named, is a control
 * that lives in whoever remembers to come back and add a rule (rule 10 of the
 * project document).
 *
 * <p><b>Nothing is open, including a health check, and that is a gap rather
 * than a decision.</b> {@code application.yaml} exposes {@code health} and
 * {@code info}, but the actuator is not a dependency of this module, so neither
 * endpoint exists to be reached: the configuration has been describing
 * something absent. Adding the actuator is a dependency and therefore Ayyoub's
 * call (rule 6); the day it is taken, an orchestrator needs {@code
 * /actuator/health} permitted here, and that is one line and a test beside the
 * ones in {@code ApiSecurityTests}.
 */
@Configuration
@EnableConfigurationProperties(ApiSecurityProperties.class)
public class ApiSecurityConfiguration {

    /**
     * Stateless, and no session is ever created.
     *
     * <p>A caller is whoever their bearer token says, on every request, and
     * nothing is remembered between two of them. That also removes the reason
     * CSRF protection exists: there is no ambient credential a browser could be
     * tricked into attaching, because the token has to be put in a header by
     * the code making the call.
     */
    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http, ApiSecurityProperties properties, JwtDecoder decoder)
            throws Exception {
        return http.securityMatcher("/**")
                .authorizeHttpRequests(requests -> requests
                        // A dispatch type and not a path. When a request is
                        // refused or a handler throws, the container dispatches
                        // the same request again at /error to render the body,
                        // and that second dispatch comes back through this
                        // chain: without this line every 404 and every 500 is
                        // answered as a 401, including the refusals below,
                        // which would describe the wrong problem to whoever is
                        // reading. It opens nothing, because a client cannot
                        // ask for an ERROR dispatch; only the container makes
                        // one. Watched failing by ApiSecurityTests.
                        .dispatcherTypeMatchers(DispatcherType.ERROR)
                        .permitAll()
                        .requestMatchers("/api/**")
                        .hasAuthority("SCOPE_" + properties.readScope())
                        // Everything else, named or not, now and in the future.
                        .anyRequest()
                        .denyAll())
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.decoder(decoder)))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(csrf -> csrf.disable())
                .build();
    }

    /**
     * The decoder, built from the realm and then given the audience check.
     *
     * <p>{@link JwtDecoders#fromIssuerLocation} reads the realm's own
     * advertisement of itself to find the signing keys, so the keys are never
     * configured by hand and a key rotation needs no deploy.
     *
     * <p>The default validators are kept and the audience one is added beside
     * them, rather than replaced: {@code JwtValidators.createDefaultWithIssuer}
     * is expiry, not-before and issuer, and a configuration that set only the
     * audience would be trading one check for another.
     *
     * <p><b>Built on the first request and not at startup</b>, which is what
     * {@link SupplierJwtDecoder} is for. Reading the realm's advertisement is a
     * network call, so doing it eagerly would mean Lineward refuses to start
     * whenever Keycloak is slower to come up than it is, and an aggregation
     * that needs no token would be lost to an API that does. Nothing is
     * weakened by the delay: no token is accepted until the keys have been
     * fetched, so the first request either gets them or is refused.
     */
    @Bean
    JwtDecoder jwtDecoder(ApiSecurityProperties properties) {
        return new SupplierJwtDecoder(() -> {
            NimbusJwtDecoder decoder = JwtDecoders.fromIssuerLocation(properties.issuerUri());
            decoder.setJwtValidator(validators(properties));
            return decoder;
        });
    }

    /**
     * Everything a token has to satisfy besides its signature.
     *
     * <p>Its own method so that there is one assembly of the checks and not
     * two. A test builds a decoder over a key it generated, because it has no
     * realm to fetch one from, and then calls this: whatever it proves about
     * the refusals, it proves about the decoder above. Inlining this into the
     * bean would let the audience check be deleted from production with every
     * test still green.
     */
    static OAuth2TokenValidator<Jwt> validators(ApiSecurityProperties properties) {
        return new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(properties.issuerUri()),
                new AudienceValidator(properties.audience()));
    }

    /**
     * Refuses a token that was minted for somebody else.
     *
     * <p>Its own type rather than a lambda because it is the check this class
     * exists to add, and a named type is what a reviewer looking for it will
     * find.
     */
    record AudienceValidator(String audience) implements OAuth2TokenValidator<Jwt> {

        @Override
        public OAuth2TokenValidatorResult validate(Jwt token) {
            List<String> addressedTo = token.getAudience();
            if (addressedTo != null && addressedTo.contains(audience)) {
                return OAuth2TokenValidatorResult.success();
            }
            // The message names what was expected and never what arrived: the
            // audiences of somebody else's token are not ours to echo back to
            // whoever sent it.
            return OAuth2TokenValidatorResult.failure(new OAuth2Error(
                    "invalid_token",
                    "the token is not addressed to '" + audience + "'",
                    "https://datatracker.ietf.org/doc/html/rfc9068#section-3"));
        }
    }

}
