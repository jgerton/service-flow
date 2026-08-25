package com.jon.serviceflow.common.api;

import java.util.ArrayList;
import java.util.List;

/** Reassembles {@code property,direction} values split by Spring's list parameter binding. */
public final class SortExpressionNormalizer {

    private SortExpressionNormalizer() {}

    public static List<String> normalize(List<String> expressions) {
        if (expressions == null || expressions.isEmpty()) {
            return expressions;
        }
        ArrayList<String> normalized = new ArrayList<>();
        for (int index = 0; index < expressions.size(); index++) {
            String expression = expressions.get(index);
            if (expression != null
                    && !expression.contains(",")
                    && index + 1 < expressions.size()
                    && isDirection(expressions.get(index + 1))) {
                normalized.add(expression + "," + expressions.get(++index));
            } else {
                normalized.add(expression);
            }
        }
        return List.copyOf(normalized);
    }

    private static boolean isDirection(String value) {
        return value != null && (value.equalsIgnoreCase("asc") || value.equalsIgnoreCase("desc"));
    }
}
