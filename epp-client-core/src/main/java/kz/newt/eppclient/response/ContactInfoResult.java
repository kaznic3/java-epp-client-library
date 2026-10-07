package kz.newt.eppclient.response;

import java.util.List;
import kz.newt.eppclient.command.ResidenceDetails;

public record ContactInfoResult(
        String id,
        String roid,
        String name,
        String organization,
        List<String> streets,
        String city,
        String province,
        String postalCode,
        String country,
        String voice,
        String fax,
        String email,
        ResidenceDetails residenceDetails) {
    public ContactInfoResult {
        streets = streets == null ? List.of() : List.copyOf(streets);
    }
}
