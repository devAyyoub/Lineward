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
 * The people, services and agents Lineward governs.
 *
 * <p>The other half of what a finding means. An orphan account says nobody
 * owns it; a drift finding names an identity, and the next question is always
 * who that is. Without this endpoint the API answers in identifiers only.
 */
@RestController
@RequestMapping("/api/v1/identities")
class IdentitiesController {

    private final IdentityReads reads;
    private final TenantTransactions tenants;
    private final UUID orgId;

    IdentitiesController(JdbcClient jdbc, TenantTransactions tenants, TenantProperties tenant) {
        this.reads = new IdentityReads(jdbc);
        this.tenants = tenants;
        this.orgId = tenant.orgId();
    }

    /**
     * @param status     one of {@link IdentityStatus}, or absent for all. Absent
     *     and not ACTIVE by default: the leavers are the population the whole
     *     platform exists to catch, and a default that hid them would hide them
     *     from exactly the person looking
     * @param department an exact match, which is what the column holds. No
     *     partial search here: a LIKE on a free text column is a table scan
     *     with a filter attached, and the day it is wanted it should be an
     *     index and not a wildcard
     */
    @GetMapping
    Page<IdentityView> identities(
            @RequestParam(required = false) IdentityStatus status,
            @RequestParam(required = false) String department,
            @RequestParam(required = false) UUID after,
            @RequestParam(required = false) Integer size) {
        int limit = Page.sizeWithin(size);
        return tenants.inTenant(orgId, () -> reads.identities(orgId, status, department, after, limit));
    }

    /** One identity, or 404 when this organization has no such id. */
    @GetMapping("/{id}")
    ResponseEntity<IdentityView> identity(@PathVariable UUID id) {
        return tenants.inTenant(orgId, () -> reads.identity(orgId, id))
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
