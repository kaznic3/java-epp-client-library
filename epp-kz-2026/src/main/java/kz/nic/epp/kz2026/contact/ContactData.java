package kz.nic.epp.kz2026.contact;

public record ContactData(
        String name,
        String org,
        ResidenceDetails residenceDetails,
        boolean registrant,
        boolean internationalPostalInfo) {

    public ContactData(String name, String org, ResidenceDetails residenceDetails,
                       boolean registrant) {
        this(name, org, residenceDetails, registrant, true);
    }

    public static ContactData local(String name, String org, ResidenceDetails residenceDetails,
                                    boolean registrant) {
        return new ContactData(name, org, residenceDetails, registrant, false);
    }
}
