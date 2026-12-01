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
import java.time.Instant;
import java.util.UUID;

/**
 * One finding, as the API serves it.
 *
 * <p>A view and not the row, which is the same separation {@code
 * GovernedAttributes} makes and for a sharper reason here: a finding row also
 * carries {@code detected_by_run_id} and {@code resolved_by_identity_id}, and
 * neither answers a question a caller asked. Who ran the pass is operational
 * detail, and who closed a finding is a person, which belongs in an audit
 * answer rather than in every page of a list.
 *
 * <p><b>The subject is three nullable fields and not one</b>, because that is
 * what the schema says: an orphan or dormant finding is about an account, an
 * unowned identity is about an identity, and a drift finding is about a pair.
 * Flattening them into one "subject id" would lose which table it points at,
 * and the caller would have to infer it from the type anyway.
 *
 * @param id              the finding
 * @param type            what is wrong
 * @param state           what has been decided about it, if anything
 * @param accountId       the account it is about, for the account findings
 * @param identityId      the identity it is about, for the drift findings and
 *                        the unowned identity
 * @param entitlementId   the permission it is about, for the drift findings
 * @param firstDetectedAt when the condition was first seen, which is the age a
 *                        reviewer judges it by and is preserved across passes
 * @param lastSeenAt      the last pass that still found it true
 * @param resolvedAt      when it stopped being open, null while it is
 * @param resolutionNote  what whoever closed it said, null while it is open
 */
public record FindingView(
        UUID id,
        FindingType type,
        FindingState state,
        UUID accountId,
        UUID identityId,
        UUID entitlementId,
        Instant firstDetectedAt,
        Instant lastSeenAt,
        Instant resolvedAt,
        String resolutionNote) {}
