package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.CommandValidation.copy;
import static kz.newt.eppclient.command.CommandValidation.required;

import java.util.List;

public record PostalInfo(
        String type,
        String name,
        String organization,
        List<String> streets,
        String city,
        String province,
        String postalCode,
        String country) {
    public PostalInfo {
        type = required(type, "postal type");
        if (!type.equals("int") && !type.equals("loc"))
            throw new IllegalArgumentException("Postal type must be int or loc");
        streets = copy(streets);
        if (streets.size() > 3) throw new IllegalArgumentException("At most three streets");
        if (!streets.isEmpty()
                || city != null
                || province != null
                || postalCode != null
                || country != null) {
            city = required(city, "city");
            country = required(country, "country");
            if (!country.matches("[A-Za-z]{2}"))
                throw new IllegalArgumentException("Country must be ISO-2");
        }
    }
}
