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
/**
 * Internal to M2: the HTTP surface, which is reconciliation's output made
 * readable by something other than a database client.
 *
 * <p><b>The controller and the query live together on purpose.</b> Splitting
 * them into a {@code web} and a {@code query} package would force {@link
 * AggregationReads} and both view records to become public so the controllers
 * could see them, and a separation that has to widen access to survive is the
 * wrong separation (rule 11). Nothing outside M2 reads these, so nothing
 * outside M2 can name them.
 *
 * <p>Read in this order:
 * <ol>
 * <li>{@link FindingsController}: what reconciliation concluded, which is what the API is for
 * <li>{@link AccountsController}: the accounts behind those conclusions
 * <li>{@link AggregationReads}: the two queries both of them run
 * </ol>
 */
package com.lineward.aggregation.web;
