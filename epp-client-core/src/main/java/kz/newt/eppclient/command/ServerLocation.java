package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.required;

/** Физическое размещение серверного оборудования из расширения srvloc-1.0. */
public record ServerLocation(String street, String city, String province) {
    public ServerLocation {
        street = limited(street, "server street");
        city = limited(city, "server city");
        province = limited(province, "server region");
    }

    private static String limited(String value, String name) {
        String result = required(value, name);
        if (result.length() > 255) {
            throw new IllegalArgumentException(name + " must not exceed 255 characters");
        }
        return result;
    }
}
