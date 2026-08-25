/**
 * Shared HTTP contracts used by feature modules.
 *
 * <p>Request and response DTOs are immutable records in each feature's {@code api} package.
 * Controllers validate request DTOs and delegate to their own application service. Mapping is
 * explicit, one-way, and performed by a feature-owned {@link
 * com.jon.serviceflow.common.api.DtoMapper}; JPA entities are never serialized or accepted as API
 * input. Cross-feature calls target application services or purpose-built projections, never
 * another feature's controller or repository.</p>
 */
package com.jon.serviceflow.common.api;
