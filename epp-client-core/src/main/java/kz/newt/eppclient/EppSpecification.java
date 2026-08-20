package kz.newt.eppclient;

import java.util.Arrays;
import java.util.Comparator;

/** Поддерживаемые версии спецификации KazNIC; идентификатор — дата в формате ISO. */
public enum EppSpecification {
    KAZNIC_2026_06_01("2026-06-01");

    private final String id;

    EppSpecification(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    /**
     * Самая поздняя поддерживаемая спецификация; используется сессией по умолчанию. Порядок задаёт
     * дата в {@link #id()}, а не порядок объявления констант.
     */
    public static EppSpecification latest() {
        return Arrays.stream(values())
                .max(Comparator.comparing(EppSpecification::id))
                .orElseThrow();
    }
}
