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
package com.lineward.connector.okta;

import static org.assertj.core.api.Assertions.assertThat;

import com.lineward.connector.okta.OktaDemoSlice.Case;
import com.lineward.connector.okta.OktaDemoSlice.SeedAccount;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * What the slice has to be true about itself, checkable without an Okta
 * organization or a network.
 *
 * <p>These exist because the expensive failure of this task is not a bad
 * request, it is discovering after seeding that the slice demonstrates nothing,
 * in an organization whose accounts hold the
 * only copy of what went wrong.
 */
class OktaDemoSliceTests {

    @Test
    @DisplayName("the slice is exactly the size somebody decided on")
    void stays_within_its_budget() {
        assertThat(OktaDemoSlice.accounts())
                .as("the organization caps nothing any more, so this test is the only thing between a"
                        + " demonstration slice and a population nobody chose. Growing it means editing"
                        + " DELIBERATE_SIZE too, which is the point")
                .hasSize(OktaDemoSlice.DELIBERATE_SIZE);
    }

    @Test
    @DisplayName("every finding the demo promises has an account behind it")
    void covers_each_case() {
        List<Case> covered = OktaDemoSlice.accounts().stream().map(SeedAccount::demonstrates).toList();

        assertThat(covered)
                .as("an uncovered case is a finding the demo claims and cannot show")
                .contains(Case.MATCHED, Case.DORMANT, Case.LEAVER_STILL_ENABLED, Case.UNOWNED_SERVICE_ACCOUNT);
    }

    @Test
    @DisplayName("the people come from the HR seed and not from this file")
    void names_resolve_against_the_fixed_seed() {
        SeedAccount first = OktaDemoSlice.accounts().getFirst();

        // Pinned on purpose. If the simulator's seed ever moves, this fails
        // here rather than in an Okta organization that now holds strangers.
        assertThat(first.employeeNumber()).isEqualTo("E-0002");
        assertThat(first.email()).isEqualTo("brais.castro@lineward.example");
        assertThat(first.firstName()).isEqualTo("Brais");
    }

    @Test
    @DisplayName("an account belongs to nobody if and only if it is a service account")
    void ownerless_and_service_account_are_the_same_set() {
        List<SeedAccount> accounts = OktaDemoSlice.accounts();

        // Both directions, because each one fails differently. An ownerless
        // account that is not a service account is a person the slice lost,
        // and a service account that correlates is a finding the demo claims
        // and cannot show.
        assertThat(accounts.stream().filter(account -> !account.shouldMatch()).toList())
                .as("every account without an owner has to be one the slice meant to leave ownerless")
                .isNotEmpty()
                .allSatisfy(account -> {
                    assertThat(account.demonstrates()).isEqualTo(Case.UNOWNED_SERVICE_ACCOUNT);
                    assertThat(account.login()).startsWith("svc-");
                });

        assertThat(accounts.stream().filter(account -> account.login().startsWith("svc-")).toList())
                .as("a service account that correlates would quietly stop demonstrating anything")
                .allSatisfy(account -> assertThat(account.shouldMatch()).isFalse());
    }

    @Test
    @DisplayName("no application is assigned to somebody the slice does not seed")
    void assignments_name_only_seeded_accounts() {
        List<String> seeded = OktaDemoSlice.accounts().stream().map(SeedAccount::login).toList();

        // The seeder would report this as a refusal and carry on, so without
        // this test a mistyped login is a grant that quietly never happens and
        // a demonstration that quietly proves less than it claims.
        assertThat(OktaDemoSlice.applications())
                .isNotEmpty()
                .allSatisfy(application -> assertThat(seeded)
                        .as("%s is assigned to accounts this slice does not create", application.label())
                        .containsAll(application.assignedLogins()));
    }

    @Test
    @DisplayName("the applications carry the findings and not only the people who are fine")
    void applications_reach_the_accounts_the_demo_is_about() {
        List<String> reachingPayments = OktaDemoSlice.applications().stream()
                .filter(application -> application.label().equals("Payments console"))
                .flatMap(application -> application.assignedLogins().stream())
                .toList();

        // The sentence the demonstration exists to be able to say, held here
        // rather than in a slide: an account whose owner left and an account
        // nobody owns can both reach payments.
        assertThat(reachingPayments)
                .as("the leaver from Internal Audit has to be able to reach payments, or the finding is academic")
                .contains("svc-payments@lineward.example")
                .anySatisfy(login -> assertThat(OktaDemoSlice.accounts().stream()
                                .filter(account -> account.login().equals(login))
                                .map(SeedAccount::demonstrates)
                                .findFirst())
                        .contains(Case.LEAVER_STILL_ENABLED));
    }

    @Test
    @DisplayName("two runs of the slice produce the same people")
    void is_deterministic() {
        assertThat(OktaDemoSlice.accounts()).isEqualTo(OktaDemoSlice.accounts());
    }

    @Test
    @DisplayName("every login is unique, because Okta rejects the second one")
    void logins_do_not_collide() {
        List<String> logins = OktaDemoSlice.accounts().stream().map(SeedAccount::login).toList();

        assertThat(logins).doesNotHaveDuplicates();
    }
}
