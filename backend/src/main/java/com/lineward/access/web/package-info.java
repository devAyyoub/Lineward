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
 * Internal to M4: the HTTP surface of the catalogue.
 *
 * <p>One endpoint and one view, and the query is inline in the controller
 * rather than in a class of its own: there is a single query, and a reader
 * class holding one method would be a layer that explains nothing. The moment
 * there are two, it becomes one, the way {@code AggregationReads} already is in
 * M2.
 *
 * <p>Read in this order:
 * <ol>
 * <li>{@link ApplicationsController}: the endpoint and the query behind it
 * <li>{@link ApplicationView}: what it serves, and why it carries a flag {@code GovernedApplication} does not
 * </ol>
 */
package com.lineward.access.web;
