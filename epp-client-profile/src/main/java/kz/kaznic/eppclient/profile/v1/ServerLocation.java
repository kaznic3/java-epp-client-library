package kz.kaznic.eppclient.profile.v1;

import kz.kaznic.eppclient.command.CommandExtension;

/**
 * srvloc-1.0: street, city and state/province where the server equipment of the domain's Internet
 * resource is placed. Used on domain:create and domain:update and returned by domain:info.
 *
 * @param street street address, at most 255 characters
 * @param city city, at most 255 characters
 * @param province state or province ({@code srvloc:sp}), at most 255 characters
 */
public record ServerLocation(String street, String city, String province)
        implements CommandExtension {
    /**
     * Trims each line and collapses inner whitespace.
     *
     * @throws IllegalArgumentException if a line is blank or longer than 255 characters
     */
    public ServerLocation {
        street = line(street, "srvloc:street");
        city = line(city, "srvloc:city");
        province = line(province, "srvloc:sp");
    }

    private static String line(String value, String name) {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException(name + " is required");
        String result = value.trim().replaceAll("\\s+", " ");
        if (result.length() > 255)
            throw new IllegalArgumentException(name + " must be at most 255 characters");
        return result;
    }
}
