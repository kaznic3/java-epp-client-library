package kz.newt.eppclient.protocol;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/**
 * Преобразование скалярных типов XML Schema в типы java.time и обратно. На эти методы ссылается
 * {@code src/main/xjb/bindings.xjb}, поэтому сигнатуры менять нельзя без правки привязок.
 *
 * <p>Разбор намеренно терпимее схемы: реестр присылает {@code dateTime} и в форме {@code
 * 2000-06-08T22:00:00.0Z}, и со смещением вместо {@code Z}.
 */
public final class EppXmlTypes {
    private EppXmlTypes() {}

    public static Instant toInstant(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return Instant.parse(value.trim());
        } catch (RuntimeException ignored) {
            return OffsetDateTime.parse(value.trim()).toInstant();
        }
    }

    public static String fromInstant(Instant value) {
        return value == null ? null : DateTimeFormatter.ISO_INSTANT.format(value);
    }

    public static LocalDate toLocalDate(String value) {
        if (value == null || value.isBlank()) return null;
        String text = value.trim();
        // xs:date допускает смещение; берём саму дату, а не пересчитываем её в UTC.
        return LocalDate.parse(text.substring(0, 10));
    }

    public static String fromLocalDate(LocalDate value) {
        return value == null ? null : value.toString();
    }

    /** hexBinary и base64Binary остаются текстом: библиотека не интерпретирует их содержимое. */
    public static String toText(String value) {
        return value == null ? null : value.trim();
    }

    public static String fromText(String value) {
        return value;
    }

    /**
     * Флаг {@code contact:disclose}: наружу уходит в форме 1/0 — именно её реестр KazNIC получал от
     * прежнего клиента. Схема допускает и {@code true/false}, поэтому разбор понимает обе формы.
     * Привязка объявлена точечно в {@code bindings.xjb}: остальные булевы значения стандартные.
     */
    public static Boolean toDiscloseFlag(String value) {
        if (value == null) return null;
        String text = value.trim();
        return "1".equals(text) || "true".equalsIgnoreCase(text);
    }

    public static String fromDiscloseFlag(Boolean value) {
        if (value == null) return null;
        return value ? "1" : "0";
    }

    /**
     * Дата истечения приходит как {@code xs:dateTime}, а в модели ответа хранится как дата. Реестр
     * присылает время в UTC, поэтому зона задана явно и не берётся из настроек JVM.
     */
    public static LocalDate toLocalDateUtc(Instant value) {
        return value == null ? null : LocalDate.ofInstant(value, ZoneOffset.UTC);
    }
}
