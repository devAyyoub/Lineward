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

import com.lineward.shared.Page;
import com.lineward.shared.TenantProperties;
import com.lineward.shared.TenantTransactions;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The accounts Lineward has read out of the target systems.
 *
 * <p>The evidence behind a finding. A reviewer looking at an orphan wants to
 * see the account it is about, and a reviewer looking at a system wants the
 * accounts nobody answers for: the first is the single read below, the second
 * is {@code ?application=...&correlated=false}.
 */
@RestController
@RequestMapping("/api/v1/accounts")
class AccountsController {

    private final AggregationReads reads;
    private final TenantTransactions tenants;
    private final UUID orgId;

    AccountsController(JdbcClient jdbc, TenantTransactions tenants, TenantProperties tenant) {
        this.reads = new AggregationReads(jdbc);
        this.tenants = tenants;
        this.orgId = tenant.orgId();
    }

    /**
     * @param application the target system, by id. Absent reads every system
     * @param correlated  absent for all accounts, false for the orphans, true
     *     for the ones that belong to somebody
     */
    @GetMapping
    Page<AccountView> accounts(
            @RequestParam(required = false) UUID application,
            @RequestParam(required = false) Boolean correlated,
            @RequestParam(required = false) UUID after,
            @RequestParam(required = false) Integer size) {
        int limit = Page.sizeWithin(size);
        return tenants.inTenant(orgId, () -> reads.accounts(orgId, application, correlated, after, limit));
    }

    /**
     * One account.
     *
     * <p>404 and not an empty body for an id that is not here, which includes
     * an id that belongs to another organization: the tenant predicate and the
     * row level security policy both leave it out, and the caller gets the
     * same answer either way. Telling the two apart would be telling a caller
     * that something exists somewhere they cannot see.
     */
    @GetMapping("/{id}")
    ResponseEntity<AccountView> account(@PathVariable UUID id) {
        return tenants.inTenant(orgId, () -> reads.account(orgId, id))
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
