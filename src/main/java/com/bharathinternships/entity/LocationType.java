package com.bharathinternships.entity;

import java.util.Locale;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum LocationType {
    REMOTE("Remote"),
    ON_SITE("On-site"),
    HYBRID("Hybrid");

    private final String label;

    LocationType(String label) {
        this.label = label;
    }

    @JsonCreator
    public static LocationType fromValue(String value) {
        if (value == null) {
            return null;
        }

        return switch (value.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_')) {
            case "REMOTE" -> REMOTE;
            case "ON_SITE", "ONSITE" -> ON_SITE;
            case "HYBRID" -> HYBRID;
            default -> throw new IllegalArgumentException("Location type must be Remote, On-site, or Hybrid.");
        };
    }

    @JsonValue
    public String getLabel() {
        return label;
    }
}
