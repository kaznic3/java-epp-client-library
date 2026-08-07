package kz.nic.epp.kz2026.contact;

import java.util.ArrayList;
import java.util.Objects;
import java.util.regex.Pattern;

public final class KzContactValidator {
    private static final Pattern KZ_ID = Pattern.compile("[0-9]{12}");

    public ValidationResult validate(ContactData data) {
        Objects.requireNonNull(data, "data");
        ArrayList<ValidationIssue> issues = new ArrayList<>();
        boolean hasName = data.name() != null && !data.name().isBlank();
        boolean hasOrg = data.org() != null && !data.org().isBlank();
        if (!hasName && !hasOrg) {
            issues.add(new ValidationIssue("name/org", "Для контакта требуется name или org"));
        }
        if (data.registrant() && data.residenceDetails() == null) {
            issues.add(new ValidationIssue("residenceDetails",
                    "Для registrant-контакта residenceDetails обязателен"));
        }
        ResidenceDetails residence = data.residenceDetails();
        if (residence != null && "KZ".equalsIgnoreCase(residence.country())
                && !KZ_ID.matcher(residence.externalIdValue()).matches()) {
            issues.add(new ValidationIssue("residenceDetails.externalIdValue",
                    "Для country=KZ идентификатор должен содержать ровно 12 цифр"));
        }
        if (data.internationalPostalInfo() && hasName && !Transliterator.isLatinText(data.name())) {
            issues.add(new ValidationIssue("name", "name должен быть в латинской графике"));
        }
        if (data.internationalPostalInfo() && hasOrg && !Transliterator.isLatinText(data.org())) {
            issues.add(new ValidationIssue("org", "org должен быть в латинской графике"));
        }
        return new ValidationResult(issues);
    }

    public ValidationResult validateRegistrantUpdate(ContactData before, ContactData after) {
        ArrayList<ValidationIssue> issues = new ArrayList<>(validate(after).issues());
        if (before != null && after != null) {
            if (!Objects.equals(before.name(), after.name())) {
                issues.add(new ValidationIssue("name", "name registrant-контакта нельзя изменять"));
            }
            if (!Objects.equals(before.org(), after.org())) {
                issues.add(new ValidationIssue("org", "org registrant-контакта нельзя изменять"));
            }
            if (!Objects.equals(before.residenceDetails(), after.residenceDetails())) {
                issues.add(new ValidationIssue("residenceDetails",
                        "residenceDetails registrant-контакта нельзя изменять"));
            }
        }
        return new ValidationResult(issues);
    }
}
