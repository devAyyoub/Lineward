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

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

/**
 * A realm for the tests, since there is no Keycloak in one.
 *
 * <p>It replaces exactly one thing: where the signing key comes from. The
 * shipped decoder fetches a key set from the issuer over the network, which a
 * test has no issuer to do; this one is built over a key pair generated here.
 * Everything a token still has to satisfy comes from {@link
 * ApiSecurityConfiguration#validators}, so a test that watches a refusal
 * happen is watching the shipped checks and not a copy of them.
 *
 * <p>It lives in {@code com.lineward.shared} because that method is package
 * private, which is the point: the assembly of the checks is not public API,
 * and a test in another package importing a copy of it would be the failure
 * mode this class exists to avoid.
 */
public final class TestRealm {

    /** What the shipped {@code application.yaml} says, which no test here overrides. */
    public static final String ISSUER = "http://localhost:8081/realms/lineward";

    public static final String AUDIENCE = "lineward-api";
    public static final String READ_SCOPE = "lineward:read";

    /** The key this realm signs with, as far as the application is concerned. */
    public static final KeyPair KEY = generateKey();

    private TestRealm() {}

    /** A token the application will accept, for the caller that should get through. */
    public static String goodToken() {
        return token(KEY, ISSUER, AUDIENCE, READ_SCOPE, Duration.ofMinutes(5));
    }

    /** A signed token, exactly as wrong as the caller asked for. */
    public static String token(KeyPair key, String issuer, String audience, String scope, Duration validFor) {
        Instant now = Instant.now();
        try {
            SignedJWT jwt = new SignedJWT(
                    new JWSHeader.Builder(JWSAlgorithm.RS256).build(),
                    new JWTClaimsSet.Builder()
                            .issuer(issuer)
                            .audience(List.of(audience))
                            .subject("service-account-lineward-console")
                            .claim("scope", scope)
                            .issueTime(Date.from(now.minus(Duration.ofMinutes(10))))
                            .expirationTime(Date.from(now.plus(validFor)))
                            .build());
            jwt.sign(new RSASSASigner((RSAPrivateKey) key.getPrivate()));
            return jwt.serialize();
        } catch (JOSEException signingFailed) {
            throw new IllegalStateException("could not sign the test token", signingFailed);
        }
    }

    public static KeyPair generateKey() {
        try {
            KeyPairGenerator keys = KeyPairGenerator.getInstance("RSA");
            keys.initialize(2048);
            return keys.generateKeyPair();
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("every JVM has RSA", impossible);
        }
    }

    /** Swaps in the decoder above, and nothing else. */
    @TestConfiguration
    public static class Decoder {

        @Bean
        @Primary
        JwtDecoder testJwtDecoder(ApiSecurityProperties properties) {
            NimbusJwtDecoder decoder =
                    NimbusJwtDecoder.withPublicKey((RSAPublicKey) KEY.getPublic()).build();
            decoder.setJwtValidator(ApiSecurityConfiguration.validators(properties));
            return decoder;
        }
    }
}
