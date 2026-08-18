package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.ascii;
import static kz.newt.eppclient.command.EppValidation.countryCode;
import static kz.newt.eppclient.command.EppValidation.maxLength;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Полный почтовый блок контакта.
 *
 * <p>RFC 5733 допускает типы {@code int}/{@code loc} и от нуля до трёх строк улицы. Профили KazNIC
 * требуют передавать адрес как полный блок, поэтому библиотека требует хотя бы одну строку улицы,
 * город, регион, индекс и страну. Старый семипараметрический конструктор сохранён и создаёт блок
 * {@code type="int"} с одной строкой улицы.
 */
public record PostalInfo(
        ContactPostalType type,
        String name,
        String organization,
        List<String> streets,
        String city,
        String province,
        String postalCode,
        String country) {
    public PostalInfo {
        type = Objects.requireNonNull(type, "postal type");
        name = maxLength(name, "contact name", 255, false);
        organization = maxLength(organization, "organization", 255, false);
        if (name == null && organization == null) {
            throw new IllegalArgumentException("Enter contact name or organization");
        }
        Objects.requireNonNull(streets, "streets");
        if (streets.isEmpty() || streets.size() > 3) {
            throw new IllegalArgumentException(
                    "Contact address must contain between one and three street lines");
        }
        List<String> checkedStreets = new ArrayList<>(streets.size());
        for (String street : streets) {
            checkedStreets.add(maxLength(street, "street", 255, true));
        }
        streets = List.copyOf(checkedStreets);
        city = maxLength(city, "city", 255, true);
        province = maxLength(province, "region", 255, true);
        postalCode = maxLength(postalCode, "postal code", 16, true);
        country = countryCode(country, "country");
        if (type == ContactPostalType.INTERNATIONAL) {
            ascii(name, "international contact name");
            ascii(organization, "international organization");
            for (String street : streets) ascii(street, "international street");
            ascii(city, "international city");
            ascii(province, "international region");
            ascii(postalCode, "international postal code");
        }
    }

    public PostalInfo(
            String name,
            String organization,
            String street,
            String city,
            String province,
            String postalCode,
            String country) {
        this(
                ContactPostalType.INTERNATIONAL,
                name,
                organization,
                Collections.singletonList(street),
                city,
                province,
                postalCode,
                country);
    }

    /** Первая строка улицы для обратной совместимости старого API. */
    public String street() {
        return streets.getFirst();
    }

    public static final class Builder {
        private ContactPostalType type = ContactPostalType.INTERNATIONAL;
        private String name;
        private String organization;
        private final List<String> streets = new ArrayList<>();
        private String city;
        private String province;
        private String postalCode;
        private String country;

        public Builder type(ContactPostalType value) {
            type = value;
            return this;
        }

        public Builder name(String value) {
            name = value;
            return this;
        }

        public Builder organization(String value) {
            organization = value;
            return this;
        }

        /** Заменяет все строки улицы одной строкой. */
        public Builder street(String value) {
            streets.clear();
            streets.add(value);
            return this;
        }

        public Builder addStreet(String value) {
            streets.add(value);
            return this;
        }

        public Builder streets(List<String> values) {
            streets.clear();
            streets.addAll(Objects.requireNonNull(values, "streets"));
            return this;
        }

        public Builder city(String value) {
            city = value;
            return this;
        }

        public Builder province(String value) {
            province = value;
            return this;
        }

        public Builder postalCode(String value) {
            postalCode = value;
            return this;
        }

        public Builder country(String value) {
            country = value;
            return this;
        }

        public PostalInfo build() {
            return new PostalInfo(
                    type, name, organization, streets, city, province, postalCode, country);
        }
    }
}
