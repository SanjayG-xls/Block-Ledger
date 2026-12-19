package dev.sanjay.blockledger.model;

import java.util.Locale;

public final class CollectionFilter {
    private CollectionFilter() {}

    public static boolean mined(int filter, boolean confirmed, boolean trackable, long count, int minimum) {
        return switch (filter) {
            case 1 -> confirmed && count > 0 && count >= minimum;
            case 2 -> confirmed && trackable && count == 0;
            default -> true;
        };
    }

    public static boolean matches(String query, String label, String id) {
        String needle = query.strip().toLowerCase(Locale.ROOT);
        return label.toLowerCase(Locale.ROOT).contains(needle) || id.toLowerCase(Locale.ROOT).contains(needle);
    }

    public static boolean mobs(int filter, boolean confirmed, boolean living, long kills, long deaths) {
        return switch (filter) {
            case 1 -> living && confirmed && kills > 0;
            case 2 -> living && confirmed && kills == 0;
            case 3 -> living && confirmed && deaths > 0;
            case 4 -> !living && confirmed && (kills > 0 || deaths > 0);
            default -> living;
        };
    }
}