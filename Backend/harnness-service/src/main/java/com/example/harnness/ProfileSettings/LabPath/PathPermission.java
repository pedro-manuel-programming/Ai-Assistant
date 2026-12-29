package com.example.harnness.ProfileSettings.LabPath;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Locale;

public enum PathPermission {
    ALLOWED,
    BLOCKED;

    @JsonCreator
    public static PathPermission from(String value) {
        try {
            return value == null ? null : valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Permission must be allowed or blocked", exception);
        }
    }

    @JsonValue
    public String jsonValue() {
        return name().toLowerCase(Locale.ROOT);
    }
}
