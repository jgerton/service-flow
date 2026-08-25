package com.jon.serviceflow.common.api;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public final class PageRequestFactory {

    public static final int DEFAULT_PAGE = 0;
    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 100;

    private PageRequestFactory() {}

    /**
     * Builds a bounded page request. Each sort value uses {@code property[,asc|desc]}.
     * Default sort fields are appended as tie-breakers so every page has deterministic ordering.
     */
    public static Pageable create(
            Integer requestedPage,
            Integer requestedSize,
            List<String> requestedSort,
            Set<String> allowedSortProperties,
            Sort defaultSort) {
        int page = requestedPage == null ? DEFAULT_PAGE : requestedPage;
        int size = requestedSize == null ? DEFAULT_SIZE : requestedSize;

        if (page < 0) {
            throw new InvalidPageRequestException("page", "must be greater than or equal to 0");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw new InvalidPageRequestException("size", "must be between 1 and " + MAX_SIZE);
        }
        if (defaultSort == null || defaultSort.isUnsorted()) {
            throw new IllegalArgumentException("A deterministic default sort is required");
        }

        Sort sort = parseSort(requestedSort, Set.copyOf(allowedSortProperties));
        sort = appendMissingTieBreakers(sort, defaultSort);
        return PageRequest.of(page, size, sort);
    }

    private static Sort parseSort(List<String> requestedSort, Set<String> allowedProperties) {
        if (requestedSort == null || requestedSort.isEmpty()) {
            return Sort.unsorted();
        }

        List<Sort.Order> orders = new ArrayList<>();
        for (String expression : requestedSort) {
            if (expression == null || expression.isBlank()) {
                throw new InvalidPageRequestException("sort", "must use property[,asc|desc]");
            }
            String[] parts = expression.split(",", -1);
            if (parts.length > 2 || parts[0].isBlank()) {
                throw new InvalidPageRequestException("sort", "must use property[,asc|desc]");
            }

            String property = parts[0].trim();
            if (!allowedProperties.contains(property)) {
                throw new InvalidPageRequestException("sort", "unsupported property: " + property);
            }

            Sort.Direction direction = Sort.Direction.ASC;
            if (parts.length == 2) {
                try {
                    direction = Sort.Direction.fromString(parts[1].trim().toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException exception) {
                    throw new InvalidPageRequestException("sort", "direction must be asc or desc");
                }
            }
            orders.add(new Sort.Order(direction, property));
        }
        return Sort.by(orders);
    }

    private static Sort appendMissingTieBreakers(Sort requested, Sort defaultSort) {
        if (requested.isUnsorted()) {
            return defaultSort;
        }
        Set<String> properties = new HashSet<>();
        requested.forEach(order -> properties.add(order.getProperty()));
        List<Sort.Order> missing = defaultSort.stream()
                .filter(order -> !properties.contains(order.getProperty()))
                .toList();
        return missing.isEmpty() ? requested : requested.and(Sort.by(missing));
    }
}
