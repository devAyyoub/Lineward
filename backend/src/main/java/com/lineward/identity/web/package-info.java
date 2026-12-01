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
 * Internal to M1: the HTTP surface, which is the governed population made
 * readable.
 *
 * <p>The query and the controller live together for the reason rule 11 gives:
 * separating them would force {@link IdentityReads} to become public so the
 * controller could see it, and nothing outside M1 reads these.
 *
 * <p>Read in this order:
 * <ol>
 * <li>{@link IdentitiesController}: the two endpoints
 * <li>{@link IdentityReads}: the queries behind them, and why they are not on {@code IdentityLookup}
 * </ol>
 */
package com.lineward.identity.web;
