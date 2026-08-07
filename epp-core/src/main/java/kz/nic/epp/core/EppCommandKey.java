package kz.nic.epp.core;

import java.util.Objects;

public record EppCommandKey(String operation, String object, String specificationVersion) {
    public EppCommandKey {
        operation = require(operation, "operation");
        object = require(object, "object");
        specificationVersion = require(specificationVersion, "specificationVersion");
    }

    private static String require(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
