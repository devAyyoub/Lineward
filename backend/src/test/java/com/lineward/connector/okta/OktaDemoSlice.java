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

import com.lineward.datagen.HrPopulationGenerator;
import com.lineward.datagen.model.HrPopulationSpec;
import com.lineward.datagen.model.SyntheticEmployee;
import com.lineward.datagen.model.SyntheticHrPopulation;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Which people the Okta demo organization holds, and why each one is there.
 *
 * <p><b>The shape of this is the decision, not the list.</b> Every other target
 * system in this project holds the whole company: the HR simulator, Keycloak
 * and OpenLDAP all serve five thousand people, because they cost nothing and we
 * host them. Okta holds a chosen slice instead, <b>one account per thing the
 * demo has to show</b>: for a demonstration, ten accounts that prove four
 * findings are worth more than five thousand that prove the same four.
 *
 * <p><b>That used to be forced and is now chosen, which is worth keeping
 * straight.</b> Until 2026-12-14 this organization was an Okta Integrator Free
 * org capped at ten active users, read from the panel on 2026-11-04, and the
 * slice was the only shape that fit. The organization it runs against now has
 * no such cap, so the cap is gone and the argument above is not: a reader who
 * has to hold five thousand accounts in their head to find the three that
 * matter has been shown nothing. The number is a budget we set, and
 * {@link #DELIBERATE_SIZE} is where it is spent.
 *
 * <p><b>The people are not invented.</b> They are grown from the same seed the
 * HR simulator uses, so the person behind an Okta account is the same person
 * Lineward ingested from HR, down to the employee number that correlation
 * matches on. Inventing a parallel set would make every Okta account an orphan
 * for an uninteresting reason.
 *
 * <p><b>What is deliberately not here: drift.</b> A drifted grant is one the
 * target system has and birthright does not expect, and expressing that needs a
 * rule naming the entitlement in advance. LDAP and Keycloak allow it, because
 * their native values are a distinguished name and a path that a person
 * chooses. Okta's are identifiers it generates when the group is created, which
 * {@link OktaDocuments} picks on purpose so that a rename cannot break a
 * membership, and which no rule file can name before the group exists. So in
 * Okta every membership would read as unexpected and the finding would be
 * trivially true. Drift is demonstrated against the two systems where the
 * comparison means something, decided on 2026-11-22.
 */
public final class OktaDemoSlice {

    /**
     * The fixture of section 10.2, matching {@code hr-simulator/application.yaml}.
     *
     * <p>Copied rather than read from that service: the slice has to be
     * computable without anything running, and a seed is part of the fixture
     * rather than a setting. If the simulator's seed ever changes, the test
     * below fails and says so.
     */
    public static final HrPopulationSpec SPEC =
            new HrPopulationSpec(20261016L, 5_000, LocalDate.parse("2026-10-15"), 0.03);

    /**
     * How many accounts the slice is allowed to hold.
     *
     * <p>A budget and not a vendor limit, which is the whole point of it being
     * here: the organization no longer caps anything, so nothing outside this
     * file stops the slice from drifting into a population. A test pins the
     * slice to this number exactly, so growing it is an edit in two places and
     * therefore a decision somebody took, rather than one account added at a
     * time until nobody can say what the demo is for.
     */
    public static final int DELIBERATE_SIZE = 10;

    private OktaDemoSlice() {}

    /** What an account in the slice is there to demonstrate. */
    public enum Case {
        /** Nothing wrong with it. Without these the findings have nothing to stand against. */
        MATCHED,
        /** Never signed in, which is the only form of dormancy that can be seeded. */
        DORMANT,
        /** HR says this person left and the account is still alive. */
        LEAVER_STILL_ENABLED,
        /** No employee number, so no rule can find an owner for it. */
        UNOWNED_SERVICE_ACCOUNT
    }

    /**
     * One account to create.
     *
     * @param employeeNumber the number HR asserts, or {@code null} for an
     *                       account that belongs to nobody on purpose
     */
    public record SeedAccount(
            String login,
            String email,
            String firstName,
            String lastName,
            String employeeNumber,
            String department,
            Case demonstrates) {

        /** Whether correlation should be able to find an owner for this one. */
        public boolean shouldMatch() {
            return employeeNumber != null;
        }
    }

    /**
     * The slice, in the order it is created.
     *
     * <p>Eight people out of the generated company plus two accounts that
     * deliberately have no person behind them.
     *
     * <p><b>Each finding appears more than once, which is the reason the slice
     * grew past seven on 2026-12-23.</b> A finding that shows up once reads as
     * a curiosity and the room argues about that one account; the same finding
     * three times reads as a pattern and the room argues about the process that
     * produced it. The second argument is the one worth having.
     *
     * <p><b>And the departments are spread on purpose.</b> Correlation is
     * uninteresting when everybody is an engineer, and a leaver from Internal
     * Audit who still has access is a different conversation from an engineer
     * who does. The groups follow the departments, so spreading them is also
     * what gives the catalogue more than one group to find.
     */
    public static List<SeedAccount> accounts() {
        SyntheticHrPopulation population = HrPopulationGenerator.generate(SPEC);
        List<SeedAccount> slice = new ArrayList<>();
        slice.add(from(population, "E-0002", Case.MATCHED));
        slice.add(from(population, "E-0003", Case.MATCHED));
        slice.add(from(population, "E-0004", Case.MATCHED));
        slice.add(from(population, "E-0005", Case.DORMANT));
        slice.add(from(population, "E-3894", Case.LEAVER_STILL_ENABLED));
        slice.add(from(population, "E-3293", Case.LEAVER_STILL_ENABLED));
        slice.add(new SeedAccount(
                "svc-reporting@lineward.example",
                "svc-reporting@lineward.example",
                "Reporting",
                "Service",
                null,
                "Engineering",
                Case.UNOWNED_SERVICE_ACCOUNT));
        // The control that stops the demo reading as a list of problems: an
        // executive whose account is exactly what HR says it should be.
        slice.add(from(population, "E-0001", Case.MATCHED));
        // Internal Audit, left on 2026-10-14 and still enabled. The department
        // is the point: this is the account whose continued access an auditor
        // cannot defend.
        slice.add(from(population, "E-4935", Case.LEAVER_STILL_ENABLED));
        // A second ownerless account, in Finance rather than Engineering, so
        // that "no owner" cannot be read as something that only happens to
        // engineering tooling.
        slice.add(new SeedAccount(
                "svc-payments@lineward.example",
                "svc-payments@lineward.example",
                "Payments",
                "Service",
                null,
                "Finance",
                Case.UNOWNED_SERVICE_ACCOUNT));
        return List.copyOf(slice);
    }

    /**
     * One application to register, and who is assigned to it.
     *
     * @param assignedLogins the logins that get the assignment, which must be
     *     accounts {@link #accounts()} seeds
     */
    public record SeedApplication(String label, String url, Set<String> assignedLogins) {}

    /**
     * The applications the organization registers.
     *
     * <p><b>This is the half of Okta's access that a catalogue of groups would
     * miss.</b> Being assigned to an application in Okta is a grant in its own
     * right and not a consequence of a group, which is why the connector walks
     * two populations. Until 2026-12-23 the organization had only the
     * applications Okta put there itself, so that half of the catalogue was
     * real but had nothing in it worth reading.
     *
     * <p><b>The assignments are chosen so that the findings mean something in
     * business terms, not just in Okta's.</b> The account that left Internal
     * Audit and the one nobody owns can both reach the payments console: that
     * is the sentence the demonstration exists to be able to say, and it is
     * true in the data rather than in a slide. Reporting reaches the
     * warehouse, which is dull on purpose, because a finding needs something
     * unremarkable to stand against.
     *
     * <p>Bookmark applications, because they are the cheapest thing Okta will
     * register and nothing here ever signs into them. What is being
     * demonstrated is who can reach what, and for that an application only has
     * to exist and be assigned.
     */
    public static List<SeedApplication> applications() {
        return List.of(
                new SeedApplication(
                        "Payments console",
                        "https://payments.lineward.example",
                        Set.of(
                                loginOf("E-4935"),
                                "svc-payments@lineward.example",
                                loginOf("E-0001"))),
                new SeedApplication(
                        "Customer records",
                        "https://crm.lineward.example",
                        Set.of(loginOf("E-0002"), loginOf("E-0003"), loginOf("E-3894"))),
                new SeedApplication(
                        "Reporting warehouse",
                        "https://warehouse.lineward.example",
                        Set.of("svc-reporting@lineward.example", loginOf("E-0004"))));
    }

    /**
     * The login of a seeded account, by the employee number the slice names it
     * with.
     *
     * <p>Looked up through {@link #accounts()} rather than written out, so an
     * assignment can never name somebody the slice does not seed.
     */
    private static String loginOf(String employeeNumber) {
        return accounts().stream()
                .filter(account -> employeeNumber.equals(account.employeeNumber()))
                .map(SeedAccount::login)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "an application is assigned to " + employeeNumber + ", which the slice does not seed"));
    }

    /** The groups the slice needs, derived from it rather than listed twice. */
    public static Set<String> groups() {
        Set<String> names = new LinkedHashSet<>();
        for (SeedAccount account : accounts()) {
            names.add(groupOf(account));
        }
        return Set.copyOf(names);
    }

    /** Which group an account belongs in. One per department present in the slice. */
    public static String groupOf(SeedAccount account) {
        return "dept-" + account.department().toLowerCase().replace(' ', '-');
    }

    private static SeedAccount from(SyntheticHrPopulation population, String employeeNumber, Case demonstrates) {
        Optional<SyntheticEmployee> found = population.find(employeeNumber);
        SyntheticEmployee employee = found.orElseThrow(() -> new IllegalStateException(
                "the slice names " + employeeNumber + ", which this seed does not produce."
                        + " Either the seed changed or the number is wrong, and both are worth stopping for"));
        if (employee.email() == null) {
            throw new IllegalStateException(
                    employeeNumber + " has no email, so it cannot be an Okta login. Pick another one");
        }
        return new SeedAccount(
                employee.email(),
                employee.email(),
                employee.firstName(),
                employee.lastName(),
                employee.employeeNumber(),
                employee.department(),
                demonstrates);
    }
}
