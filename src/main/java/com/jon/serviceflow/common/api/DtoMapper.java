package com.jon.serviceflow.common.api;

/**
 * Maps an internal model to its immutable HTTP response DTO.
 *
 * <p>Feature modules own their mappers in their {@code api} package. Controllers expose only
 * request/response DTOs; persistence entities never cross the HTTP boundary.</p>
 */
@FunctionalInterface
public interface DtoMapper<S, T> {

    T toDto(S source);
}
