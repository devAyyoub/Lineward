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

import java.time.Instant;
import java.util.UUID;

/**
 * One account read from a target system, as the API serves it.
 *
 * <p><b>{@code identityId} being null is the answer and not a gap.</b> It is
 * what makes the account an orphan, which is the single most asked question of
 * this endpoint, so it is served as a field rather than left to be inferred
 * from the absence of one.
 *
 * <p>The correlation columns come with it for the same reason: knowing an
 * account belongs to somebody is worth little without knowing whether a rule
 * decided that or a person did, because only one of those two can be wrong in
 * a way that repeats.
 *
 * @param id             the account
 * @param applicationId  the target system it lives in
 * @param nativeId       what that system calls it, which is the only identifier
 *                       that survives a re-read
 * @param username       the login, where the system has one
 * @param email          as the target system holds it, which is not necessarily
 *                       what HR holds
 * @param displayName    what the target system shows
 * @param status         ACTIVE, DISABLED, LOCKED, DELETED or UNKNOWN. A string
 *                       and not an enum here because UNKNOWN is a real answer:
 *                       a system that does not report a status gets one anyway
 * @param lastActivityAt when it was last used, where the system reports that
 *                       at all. Null means not reported, never "never used"
 * @param identityId     whose it is, null when nobody's
 * @param correlationMethod RULE or MANUAL, null while uncorrelated
 * @param correlatedAt   when it was matched, null while uncorrelated
 * @param firstSeenAt    the first aggregation that saw it
 * @param lastSeenAt     the last one that did
 */
public record AccountView(
        UUID id,
        UUID applicationId,
        String nativeId,
        String username,
        String email,
        String displayName,
        String status,
        Instant lastActivityAt,
        UUID identityId,
        String correlationMethod,
        Instant correlatedAt,
        Instant firstSeenAt,
        Instant lastSeenAt) {}
