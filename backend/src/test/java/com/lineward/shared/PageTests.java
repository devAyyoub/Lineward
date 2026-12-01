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
package com.lineward.shared;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.DisplayNameGeneration;
import org.junit.jupiter.api.DisplayNameGenerator;
import org.junit.jupiter.api.Test;

/**
 * The two rules a page has to follow, away from any database.
 *
 * <p>{@code QueryApiTests} walks a real list through the real endpoints, which
 * is what proves the cursor works. This is the part that has no rows in it: how
 * many a caller may ask for, and the fact that a page announces a next one only
 * when there is one.
 */
@DisplayNameGeneration(DisplayNameGenerator.ReplaceUnderscores.class)
class PageTests {

    @Test
    void gives_the_default_to_a_caller_that_asked_for_nothing() {
        assertThat(Page.sizeWithin(null)).isEqualTo(Page.DEFAULT_SIZE);
    }

    @Test
    void gives_the_default_rather_than_an_empty_page_to_a_caller_that_asked_for_none() {
        assertThat(Page.sizeWithin(0)).isEqualTo(Page.DEFAULT_SIZE);
        assertThat(Page.sizeWithin(-10)).isEqualTo(Page.DEFAULT_SIZE);
    }

    @Test
    void never_hands_out_more_than_the_ceiling_however_much_is_asked_for() {
        assertThat(Page.sizeWithin(Page.MAX_SIZE + 1)).isEqualTo(Page.MAX_SIZE);
        assertThat(Page.sizeWithin(10_000)).isEqualTo(Page.MAX_SIZE);
    }

    @Test
    void honours_a_size_it_is_willing_to_serve() {
        assertThat(Page.sizeWithin(7)).isEqualTo(7);
    }

    /**
     * The row beyond the page is the signal and never an item.
     *
     * <p>Three rows for a page of two means there is more, so the page holds
     * two and points at the second. Returning the third would be a page one
     * longer than the caller asked for, and skipping it would lose the row.
     */
    @Test
    void keeps_the_page_to_the_size_asked_for_and_points_at_its_last_item() {
        Page<String> page = Page.of(List.of("a", "b", "c"), 2, item -> item);

        assertThat(page.items()).containsExactly("a", "b");
        assertThat(page.next()).isEqualTo("b");
    }

    @Test
    void says_nothing_follows_when_the_rows_ran_out_exactly() {
        Page<String> page = Page.of(List.of("a", "b"), 2, item -> item);

        assertThat(page.items()).containsExactly("a", "b");
        assertThat(page.next()).isNull();
    }

    @Test
    void says_nothing_follows_an_empty_answer() {
        Page<String> page = Page.of(List.of(), 2, item -> item);

        assertThat(page.items()).isEmpty();
        assertThat(page.next()).isNull();
    }
}
