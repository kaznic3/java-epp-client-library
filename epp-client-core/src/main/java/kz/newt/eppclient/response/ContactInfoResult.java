package kz.newt.eppclient.response;

import java.util.List;
import kz.newt.eppclient.command.ResidenceDetails;

/**
 * Typed contact:info data from the {@code int} postal form (or the only one present). Names are
 * kept exactly as the server returned them.
 */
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
        ResidenceDetails residenceDetails,
        List<String> statuses,
        String sponsoringClientId) {
    public ContactInfoResult {
        streets = streets == null ? List.of() : List.copyOf(streets);
        statuses = statuses == null ? List.of() : List.copyOf(statuses);
        sponsoringClientId = sponsoringClientId == null ? "" : sponsoringClientId;
    }

    public ContactInfoResult(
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
        this(
                id,
                roid,
                name,
                organization,
                streets,
                city,
                province,
                postalCode,
                country,
                voice,
                fax,
                email,
                residenceDetails,
                List.of(),
                "");
    }

    /** RFC 5733 2.3: the contact is referenced by another object, e.g. as a registrant. */
    public boolean linked() {
        return statuses.contains("linked");
    }
}
