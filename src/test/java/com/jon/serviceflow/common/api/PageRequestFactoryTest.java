package com.jon.serviceflow.common.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

class PageRequestFactoryTest {

    private static final Set<String> ALLOWED = Set.of("lastName", "createdAt", "id");
    private static final Sort DEFAULT_SORT = Sort.by("lastName").ascending().and(Sort.by("id").ascending());

    @Test
    void suppliesDefaultsAndDeterministicSort() {
        Pageable pageable = PageRequestFactory.create(null, null, null, ALLOWED, DEFAULT_SORT);

        assertThat(pageable.getPageNumber()).isZero();
        assertThat(pageable.getPageSize()).isEqualTo(20);
        assertThat(pageable.getSort()).containsExactly(
                Sort.Order.asc("lastName"), Sort.Order.asc("id"));
    }

    @Test
    void appendsDefaultFieldsAsTieBreakersToRequestedSort() {
        Pageable pageable = PageRequestFactory.create(
                2, 50, List.of("createdAt,desc"), ALLOWED, DEFAULT_SORT);

        assertThat(pageable.getSort()).containsExactly(
                Sort.Order.desc("createdAt"), Sort.Order.asc("lastName"), Sort.Order.asc("id"));
    }

    @Test
    void doesNotDuplicateRequestedDefaultField() {
        Pageable pageable = PageRequestFactory.create(
                0, 10, List.of("lastName,desc"), ALLOWED, DEFAULT_SORT);

        assertThat(pageable.getSort()).containsExactly(
                Sort.Order.desc("lastName"), Sort.Order.asc("id"));
    }

    @Test
    void rejectsPageAndSizeOutsideContract() {
        assertThatThrownBy(() -> PageRequestFactory.create(-1, 20, null, ALLOWED, DEFAULT_SORT))
                .isInstanceOf(InvalidPageRequestException.class)
                .hasMessage("must be greater than or equal to 0");
        assertThatThrownBy(() -> PageRequestFactory.create(0, 0, null, ALLOWED, DEFAULT_SORT))
                .isInstanceOf(InvalidPageRequestException.class)
                .hasMessage("must be between 1 and 100");
        assertThatThrownBy(() -> PageRequestFactory.create(0, 101, null, ALLOWED, DEFAULT_SORT))
                .isInstanceOf(InvalidPageRequestException.class)
                .hasMessage("must be between 1 and 100");
    }

    @Test
    void rejectsUnsupportedSortPropertyAndDirection() {
        assertThatThrownBy(() -> PageRequestFactory.create(
                        0, 20, List.of("password,asc"), ALLOWED, DEFAULT_SORT))
                .isInstanceOf(InvalidPageRequestException.class)
                .hasMessage("unsupported property: password");
        assertThatThrownBy(() -> PageRequestFactory.create(
                        0, 20, List.of("lastName,sideways"), ALLOWED, DEFAULT_SORT))
                .isInstanceOf(InvalidPageRequestException.class)
                .hasMessage("direction must be asc or desc");
    }
}
