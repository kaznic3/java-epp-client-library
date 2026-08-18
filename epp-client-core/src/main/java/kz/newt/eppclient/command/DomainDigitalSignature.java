package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.required;

import java.util.Base64;
import java.util.Objects;

/** Отделённая CMS-подпись для KZ Law Extension 2.0. */
public record DomainDigitalSignature(DomainSignerRole signerRole, String value) {
    public static final String ACTION_TYPE = "REGISTRANT-IDENTITY-VERIFICATION";
    public static final String DOCUMENT_SPECIFICATION =
            "DOC-SPEC-REGISTRANT-IDENTITY-CONFIRMATION-V1";

    public DomainDigitalSignature {
        signerRole = Objects.requireNonNull(signerRole, "domain signature signer role");
        value = required(value, "CMS signature value").replaceAll("\\s+", "");
        try {
            if (Base64.getDecoder().decode(value).length == 0) {
                throw new IllegalArgumentException("CMS signature must not be empty");
            }
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("CMS signature must be valid Base64", exception);
        }
    }
}
