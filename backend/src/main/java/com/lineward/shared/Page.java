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

import java.util.List;

/**
 * One page of an answer, and where to ask for the next.
 *
 * <p><b>A cursor and not a page number</b>, which is the same decision
 * {@code ReadCursor} made on the connector side and for a reason that applies
 * again here: an offset into a list that is being written while it is read
 * skips rows and repeats rows. Every table this API serves is keyed by a
 * {@code uuidv7}, which sorts by the moment it was created, so "everything
 * after this id" is a stable question however much arrives in between.
 *
 * <p><b>The end of a read is the absent cursor and never an empty page</b>,
 * which is the rule the SPI contract already states for target systems. A
 * client that stopped on an empty page would stop early the day a filter
 * removed every row of one page and left rows on the next.
 *
 * @param items what this page holds, which may be empty
 * @param next  what to pass as {@code after} to continue, or null when this was
 *              the last page
 */
public record Page<T>(List<T> items, String next) {

    /** What a caller gets when it asks for nothing in particular. */
    public static final int DEFAULT_SIZE = 50;

    /**
     * The most any caller gets, whatever it asks for.
     *
     * <p>A ceiling and not a refusal: a client that asks for ten thousand rows
     * is saying "as many as you will give me", and answering that with an error
     * teaches it to ask for a number it guessed rather than to follow the
     * cursor. It is also the reason the ceiling exists at all, which is that
     * one request must not be able to make the platform read a whole table into
     * memory on behalf of whoever sent it.
     */
    public static final int MAX_SIZE = 200;

    public Page {
        items = List.copyOf(items);
    }

    /** The page size actually used, given what a caller asked for. */
    public static int sizeWithin(Integer requested) {
        if (requested == null || requested < 1) {
            return DEFAULT_SIZE;
        }
        return Math.min(requested, MAX_SIZE);
    }

    /** The last page, which is the only one that says so. */
    public static <T> Page<T> last(List<T> items) {
        return new Page<>(items, null);
    }

    /**
     * Builds a page from one row more than the caller asked for.
     *
     * <p>Asking for {@code size + 1} and returning {@code size} is how a reader
     * knows there is more without counting the whole table, and it is the same
     * trick the Keycloak connector uses for the same reason: the alternative is
     * treating a short page as the end, which turns an interrupted read into a
     * complete one.
     *
     * @param rows    what the query returned, at most {@code size + 1} of them
     * @param size    what the caller asked for
     * @param cursor  how to name the last item of the page, given that item
     */
    public static <T> Page<T> of(List<T> rows, int size, java.util.function.Function<T, String> cursor) {
        if (rows.size() <= size) {
            return last(rows);
        }
        List<T> page = rows.subList(0, size);
        return new Page<>(page, cursor.apply(page.getLast()));
    }
}
