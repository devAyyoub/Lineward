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
import java.time.LocalDate;
import java.util.UUID;

/**
 * One governed identity, as the API serves it.
 *
 * <p><b>It carries the name and the email that {@code GovernedAttributes}
 * deliberately leaves out</b>, and the difference between the two is worth
 * keeping straight. That one is the projection a rule decides access with, and
 * a rule that read somebody's name would be indefensible, so the field is not
 * there to be read. This one is what a person looking at a list of people
 * needs, and a list of identities with no names would be unusable.
 *
 * <p>{@code source_system_id} is not here. Which HR feed a record arrived on is
 * an ingestion concern, and a caller of this API has nothing to do with it.
 *
 * @param id              the governed identity
 * @param type            HUMAN, SERVICE or AGENT. Lineward governs all three,
 *                        which is the point of the platform
 * @param status          what Lineward last acted on, which decides whether any
 *                        access is due at all
 * @param displayName     what to show a person
 * @param email           as the authoritative source asserts it, which is not
 *                        unique and not a key
 * @param department      the organizational unit
 * @param jobTitle        the job
 * @param location        where the person works
 * @param costCenter      who pays for them
 * @param employmentType  employee, contractor or intern
 * @param hireDate        when they started, null when the source did not say
 * @param terminationDate when they leave or left. A future date here is the
 *                        leaver everybody knows about and nobody acts on
 */
public record IdentityView(
        UUID id,
        String type,
        IdentityStatus status,
        String displayName,
        String email,
        String department,
        String jobTitle,
        String location,
        String costCenter,
        String employmentType,
        LocalDate hireDate,
        LocalDate terminationDate) {}
