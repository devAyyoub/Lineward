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
package com.lineward.identity.config;

import com.lineward.identity.IdentityIngestion;
import com.lineward.identity.IdentityLookup;
import com.lineward.identity.IdentityResolution;
import com.lineward.identity.ingest.HrIngestionRunner;
import com.lineward.identity.query.JdbcIdentityLookup;
import com.lineward.identity.query.JdbcIdentityResolution;
import com.lineward.identity.source.AuthoritativeSourceReader;
import com.lineward.identity.source.HrApiSourceReader;
import com.lineward.shared.TenantProperties;
import com.lineward.shared.TenantTransactions;
import java.time.Clock;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Wires the identity module.
 *
 * <p>The properties are enabled here rather than on the application class, so
 * that the entry point of the monolith stays ignorant of what each module
 * configures. A module that needs a setting adds it next to itself.
 */
@Configuration
@EnableConfigurationProperties(HrSourceProperties.class)
class IdentityConfiguration {

    @Bean
    AuthoritativeSourceReader hrSourceReader(HrSourceProperties properties) {
        return new HrApiSourceReader(properties.baseUrl());
    }

    /**
     * The read side of M1, which the modules that decide access ask instead of
     * querying the identity table themselves (ADR-001).
     */
    @Bean
    IdentityLookup identityLookup(JdbcClient jdbc) {
        return new JdbcIdentityLookup(jdbc);
    }

    /**
     * The lookups M2 correlates accounts with, which is the one read that goes
     * looking for an identity instead of starting from one.
     */
    @Bean
    IdentityResolution identityResolution(JdbcClient jdbc) {
        return new JdbcIdentityResolution(jdbc);
    }

    @Bean
    IdentityIngestion identityIngestion(
            AuthoritativeSourceReader source,
            JdbcClient jdbc,
            TenantTransactions tenants,
            Clock clock,
            ApplicationEventPublisher events,
            TenantProperties tenant,
            HrSourceProperties properties) {
        return HrIngestionRunner.create(
                source,
                jdbc,
                tenants,
                clock,
                events,
                tenant.orgId(),
                properties.sourceSystemCode(),
                properties.pageSize());
    }

    /**
     * A development trigger, and nothing more.
     *
     * <p>No HTTP endpoint for this yet, on purpose, and the reason narrowed in
     * KAN-16 rather than going away. The platform now authenticates its callers
     * ({@code ApiSecurityConfiguration}), so the objection is no longer that
     * anybody could reach it. It is that deciding <em>who</em> may set five
     * thousand identities in motion is an authorization question Lineward does
     * not answer yet, and a flag is a smaller thing to own than an endpoint that
     * writes identity data to whoever holds a token. The periodic schedule
     * arrives with the task that needs it.
     */
    @Bean
    @ConditionalOnProperty(name = "lineward.identity.hr.ingest-on-startup", havingValue = "true")
    // First of the three startup triggers. Spring runs ApplicationRunner beans
    // in no particular order unless they say so, and these three are the stages
    // of one chain: reading the source, reading the target systems and
    // comparing the two. Ordering them is what makes the trigger reproducible
    // instead of reproducible by luck.
    @Order(1)
    ApplicationRunner initialHrIngestion(IdentityIngestion ingestion) {
        return args -> ingestion.ingestEverything();
    }
}
