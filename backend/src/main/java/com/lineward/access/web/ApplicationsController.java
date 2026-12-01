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

import com.lineward.shared.TenantProperties;
import com.lineward.shared.TenantTransactions;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The systems this installation governs.
 *
 * <p>The index of the other two endpoints: an account and a finding both name
 * an application by id, and this is where that id gets a name. It is also the
 * only way to ask the accounts endpoint for one system, since that filter takes
 * an id.
 *
 * <p><b>No paging here, and no filter.</b> The catalogue is bounded by how many
 * systems an organization runs and is maintained by hand, so the whole list is
 * one small answer: a cursor would be machinery for a page that never has a
 * second one. The day an installation has hundreds of applications this becomes
 * wrong, and {@code Page} is already there for it.
 */
@RestController
@RequestMapping("/api/v1/applications")
class ApplicationsController {

    private final JdbcClient jdbc;
    private final TenantTransactions tenants;
    private final UUID orgId;

    ApplicationsController(JdbcClient jdbc, TenantTransactions tenants, TenantProperties tenant) {
        this.jdbc = jdbc;
        this.tenants = tenants;
        this.orgId = tenant.orgId();
    }

    /**
     * Every application of this organization, enabled or not.
     *
     * <p>Ordered by {@code code} and not by id, because this is the one list a
     * person reads as a list: it is short, it is stable, and the name is how
     * they look things up in it.
     */
    @GetMapping
    List<ApplicationView> applications() {
        return tenants.inTenant(orgId, () -> jdbc.sql(
                        """
                        SELECT id, code, name, connector_type, criticality, enabled, owner_identity_id
                          FROM application
                         WHERE org_id = :orgId
                         ORDER BY code
                        """)
                .param("orgId", orgId)
                .query((rs, row) -> new ApplicationView(
                        rs.getObject("id", UUID.class),
                        rs.getString("code"),
                        rs.getString("name"),
                        rs.getString("connector_type"),
                        rs.getString("criticality"),
                        rs.getBoolean("enabled"),
                        rs.getObject("owner_identity_id", UUID.class)))
                .list());
    }
}
