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
package com.lineward.aggregation;

/**
 * What has been decided about a finding, if anything.
 *
 * <p>The values are exactly those of {@code reconciliation_finding_state_check}
 * in V001, for the reason {@link FindingType} gives for its own: a value this
 * enum allows and the constraint refuses is a runtime failure nobody sees until
 * the row is written, so the two lists are one list kept in two places and have
 * to be compared whenever either moves.
 *
 * <p><b>Four of these are closed and one is open</b>, and the distinction the
 * reconciliation pass turns on is not that one. {@link #ACCEPTED_EXCEPTION} is
 * closed, like the three resolutions, but it means something else entirely:
 * the resolutions say this instance was dealt with, so the condition coming
 * back is news, and the exception says the condition is allowed to go on
 * happening, so it is not. That is why the pass loads both {@link #OPEN} and
 * {@link #ACCEPTED_EXCEPTION} and leaves the other three alone.
 */
public enum FindingState {

    /** Nobody has answered for it yet. */
    OPEN,

    /** The access was taken away. */
    RESOLVED_REVOKED,

    /** The access was correct after all, and the record now says so. */
    RESOLVED_LEGITIMATED,

    /**
     * Somebody decided the condition is allowed to continue. The only state
     * that suppresses a finding instead of closing an episode of it.
     */
    ACCEPTED_EXCEPTION,

    /** It stopped being true on its own, before anyone acted on it. */
    RESOLVED_EXTERNALLY
}
