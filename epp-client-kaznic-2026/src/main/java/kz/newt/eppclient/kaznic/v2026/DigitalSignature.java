package kz.newt.eppclient.kaznic.v2026;

import java.util.Base64;
import java.util.Objects;
import kz.newt.eppclient.command.CommandExtension;

/**
 * kz-law-ext 2.0 digitalSignature for domain:update: a detached CMS/CAdES-T signature (Base64) of
 * the document built by {@link #docSpecAlgorithm}. The registry accepts certificates of the
 * National Certification Authority of Kazakhstan (НУЦ РК) only and requires a TSP timestamp.
 */
public record DigitalSignature(
        ActionType actionType, DocSpec docSpecAlgorithm, SignerRole signerRole, String base64Cms)
        implements CommandExtension {

    /**
     * The XSD of kz-law-ext 2.0.1 enumerates REGISTRANT-IDENTITY-VERIFICATION; the integration
     * guide prose names it REGISTRANT-IDENTITY-CONFIRMATION. The formal schema value is sent.
     */
    public enum ActionType {
        REGISTRANT_IDENTITY_VERIFICATION("REGISTRANT-IDENTITY-VERIFICATION");

        private final String wire;

        ActionType(String wire) {
            this.wire = wire;
        }

        public String wire() {
            return wire;
        }
    }

    public enum DocSpec {
        REGISTRANT_IDENTITY_CONFIRMATION_V1("DOC-SPEC-REGISTRANT-IDENTITY-CONFIRMATION-V1");

        private final String wire;

        DocSpec(String wire) {
            this.wire = wire;
        }

        public String wire() {
            return wire;
        }
    }

    public enum SignerRole {
        CURRENT_REGISTRANT,
        NEW_REGISTRANT,
        REGISTRAR;

        public String wire() {
            return name();
        }
    }

    public DigitalSignature {
        Objects.requireNonNull(actionType, "actionType");
        Objects.requireNonNull(docSpecAlgorithm, "docSpecAlg");
        Objects.requireNonNull(signerRole, "signerRole");
        base64Cms = DetachedSignature.normalizeBase64(base64Cms);
    }

    /** Registrant identity confirmation signed by the current registrant (the usual case). */
    public static DigitalSignature registrantConfirmation(String base64Cms) {
        return new DigitalSignature(
                ActionType.REGISTRANT_IDENTITY_VERIFICATION,
                DocSpec.REGISTRANT_IDENTITY_CONFIRMATION_V1,
                SignerRole.CURRENT_REGISTRANT,
                base64Cms);
    }

    /** SHA-256 of the CMS bytes as hex; domain:info returns it as signatureHash. */
    public String sha256() {
        return DetachedSignature.sha256Hex(Base64.getDecoder().decode(base64Cms));
    }

    @Override
    public String toString() {
        return "DigitalSignature[actionType="
                + actionType.wire()
                + ", docSpecAlg="
                + docSpecAlgorithm.wire()
                + ", signerRole="
                + signerRole.wire()
                + ", sha256="
                + sha256()
                + "]";
    }
}
