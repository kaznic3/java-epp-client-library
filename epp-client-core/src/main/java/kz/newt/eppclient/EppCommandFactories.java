package kz.newt.eppclient;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/** Точка входа для выбора фабрики команд под конкретную спецификацию KazNIC. */
public final class EppCommandFactories {
    private static final kz.newt.eppclient.spec.v20260601.KazNicCommandFactory KAZNIC_2026 =
            new kz.newt.eppclient.spec.v20260601.KazNicCommandFactory();
    private static final Map<EppSpecification, EppCommandFactory> FACTORIES = factories();

    private EppCommandFactories() {}

    public static EppCommandFactory forSpecification(EppSpecification specification) {
        EppCommandFactory factory =
                FACTORIES.get(Objects.requireNonNull(specification, "specification"));
        if (factory == null) {
            throw new IllegalArgumentException("Unsupported EPP specification: " + specification);
        }
        return factory;
    }

    /** Typed factory exposing residenceDetails and other KazNIC 2026 builder additions. */
    public static kz.newt.eppclient.spec.v20260601.KazNicCommandFactory kazNic2026() {
        return KAZNIC_2026;
    }

    private static Map<EppSpecification, EppCommandFactory> factories() {
        EnumMap<EppSpecification, EppCommandFactory> factories =
                new EnumMap<>(EppSpecification.class);
        factories.put(EppSpecification.KAZNIC_2026_06_01, KAZNIC_2026);
        return Map.copyOf(factories);
    }
}
