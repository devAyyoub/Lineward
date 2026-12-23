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
package com.lineward.access.web;

import java.util.UUID;

/**
 * One governed application, as the API serves it.
 *
 * <p><b>It carries {@code enabled}, which {@code GovernedApplication} does not
 * have at all</b>, and the two are different on purpose. That one is what M2
 * reads to know which systems to go and aggregate, and a disabled system is
 * simply not in the list, so a caller cannot forget to check the flag. This one
 * is what a person reads to understand the installation, and a system Lineward
 * has stopped reading is exactly what they need to see.
 *
 * @param id              the application
 * @param code            the stable name a rule, a connector's configuration
 *                        and a human all use, for example {@code intranet}
 * @param name            what to show a person
 * @param connectorType   which kind of system holds the accounts
 * @param criticality     LOW, MEDIUM, HIGH or CRITICAL, which is what decides
 *                        how hard a finding here should be to ignore
 * @param enabled         false means Lineward no longer reads it, so its
 *                        accounts and findings are as old as the last run
 * @param ownerIdentityId who answers for it, null when nobody has been named.
 *                        Null is a governance gap and not a missing field
 */
public record ApplicationView(
        UUID id,
        String code,
        String name,
        String connectorType,
        String criticality,
        boolean enabled,
        UUID ownerIdentityId) {}
