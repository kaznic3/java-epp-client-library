package kz.newt.eppclient.kaznic.v2026;

import java.util.Base64;
import java.util.Objects;
import kz.newt.eppclient.command.CommandExtension;

/**
 * kz-law-ext 2.0 digitalSignature for domain:update: a detached CMS/CAdES-T signature (Base64) of
 * the document built by {@link #docSpecAlgorithm}. The registry accepts certificates of the
 * National Certification Authority of Kazakhstan (НУЦ РК) only and requires a TSP timestamp.
 *
 * @param actionType registry operation the signature confirms
 * @param docSpecAlgorithm algorithm that builds the signed document from domain and registrant data
 * @param signerRole party who signed the document
 * @param base64Cms detached CMS signature in Base64; whitespace is removed and the value is checked
 */
public record DigitalSignature(
        ActionType actionType, DocSpec docSpecAlgorithm, SignerRole signerRole, String base64Cms)
        implements CommandExtension {

    /**
     * The XSD of kz-law-ext 2.0.1 enumerates REGISTRANT-IDENTITY-VERIFICATION; the integration
     * guide prose names it REGISTRANT-IDENTITY-CONFIRMATION. The formal schema value is sent.
     */
    public enum ActionType {
        /** Confirms the identity of the registrant. */
        REGISTRANT_IDENTITY_VERIFICATION("REGISTRANT-IDENTITY-VERIFICATION");

        private final String wire;

        ActionType(String wire) {
            this.wire = wire;
        }

        /**
         * Returns the value sent in XML.
         *
         * @return wire value
         */
        public String wire() {
            return wire;
        }
    }

    /** Algorithm that builds the signed document from domain and registrant data. */
    public enum DocSpec {
        /** First version of the registrant identity confirmation document. */
        REGISTRANT_IDENTITY_CONFIRMATION_V1("DOC-SPEC-REGISTRANT-IDENTITY-CONFIRMATION-V1");

        private final String wire;

        DocSpec(String wire) {
            this.wire = wire;
        }

        /**
         * Returns the value sent in XML.
         *
         * @return wire value
         */
        public String wire() {
            return wire;
        }
    }

    /** Party that signed the document. */
    public enum SignerRole {
        /** Registrant currently recorded for the domain. */
        CURRENT_REGISTRANT,
        /** Registrant that takes over the domain. */
        NEW_REGISTRANT,
        /** Sponsoring registrar. */
        REGISTRAR;

        /**
         * Returns the value sent in XML.
         *
         * @return wire value
         */
        public String wire() {
            return name();
        }
    }

    /**
     * Validates the attributes and normalizes the CMS value.
     *
     * @throws NullPointerException if an attribute is null
     * @throws IllegalArgumentException if base64Cms is not a valid DER-encoded CMS structure
     */
    public DigitalSignature {
        Objects.requireNonNull(actionType, "actionType");
        Objects.requireNonNull(docSpecAlgorithm, "docSpecAlg");
        Objects.requireNonNull(signerRole, "signerRole");
        base64Cms = DetachedSignature.normalizeBase64(base64Cms);
    }

    /**
     * SHA-256 of the CMS bytes as hex; domain:info returns it as signatureHash.
     *
     * @return lower-case hexadecimal digest
     */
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
