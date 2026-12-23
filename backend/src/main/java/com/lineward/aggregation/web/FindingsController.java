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
import com.lineward.shared.Page;
import com.lineward.shared.TenantProperties;
import com.lineward.shared.TenantTransactions;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * What reconciliation concluded, served to whoever has to act on it.
 *
 * <p>The endpoint this API exists for. A finding is the output of M2 and the
 * input of every review a person does, and until now it could only be read
 * with a database client.
 *
 * <p><b>Read only, and not as a first instalment.</b> Resolving a finding is
 * somebody accepting a risk or ordering a revocation, which has to leave an
 * audit trail and go through an authorization decision Lineward does not make
 * yet. An endpoint that wrote a state here before those exist would be a
 * decision with no record of who made it.
 */
@RestController
@RequestMapping("/api/v1/findings")
class FindingsController {

    private final AggregationReads reads;
    private final TenantTransactions tenants;
    private final UUID orgId;

    FindingsController(JdbcClient jdbc, TenantTransactions tenants, TenantProperties tenant) {
        this.reads = new AggregationReads(jdbc);
        this.tenants = tenants;
        this.orgId = tenant.orgId();
    }

    /**
     * @param type  one of {@link FindingType}, or absent for all of them. An
     *     unknown value is a 400 and not an empty page, because a caller that
     *     misspells a type is asking a question Lineward cannot answer and
     *     "none of those" is a different answer from "no such thing"
     * @param state one of {@link FindingState}, or absent for all of them.
     *     Absent and not "OPEN by default": the default would hide every
     *     accepted exception from a reviewer who did not know to ask
     * @param after the id of the last finding of the previous page
     * @param size  how many are wanted, capped at {@link Page#MAX_SIZE}
     */
    @GetMapping
    Page<FindingView> findings(
            @RequestParam(required = false) FindingType type,
            @RequestParam(required = false) FindingState state,
            @RequestParam(required = false) UUID after,
            @RequestParam(required = false) Integer size) {
        int limit = Page.sizeWithin(size);
        return tenants.inTenant(orgId, () -> reads.findings(orgId, type, state, after, limit));
    }
}
