package kz.nic.epp.kz2026.law;

import kz.nic.epp.kz2026.Kz2026Spec;
import kz.nic.epp.kz2026.XmlSupport;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

public final class KzLawExtension {
    private static final Pattern SHA256_HEX = Pattern.compile("[0-9a-fA-F]{64}");
    private static final Set<String> SIGNER_ROLES = Set.of("CURRENT_REGISTRANT", "NEW_REGISTRANT", "REGISTRAR");
    private final String registrationPurpose;
    private final List<DigitalSignature> digitalSignatures;
    private final List<SignatureHash> signatureHashes;

    public KzLawExtension(String registrationPurpose,
                          List<DigitalSignature> digitalSignatures,
                          List<SignatureHash> signatureHashes) {
        this.registrationPurpose = registrationPurpose;
        this.digitalSignatures = List.copyOf(digitalSignatures == null ? List.of() : digitalSignatures);
        this.signatureHashes = List.copyOf(signatureHashes == null ? List.of() : signatureHashes);
    }

    public String registrationPurpose() {
        return registrationPurpose;
    }

    public List<DigitalSignature> digitalSignatures() {
        return digitalSignatures;
    }

    public List<SignatureHash> signatureHashes() {
        return signatureHashes;
    }

    public List<String> validationErrors() {
        ArrayList<String> errors = new ArrayList<>();
        if (registrationPurpose != null
                && (registrationPurpose.isBlank() || registrationPurpose.length() > 255)) {
            errors.add("registration-purpose должен содержать от 1 до 255 символов");
        }
        digitalSignatures.forEach(signature -> validateSignature(signature, errors));
        for (SignatureHash hash : signatureHashes) {
            if (!SHA256_HEX.matcher(hash.value()).matches()) {
                errors.add("signatureHash должен быть SHA-256 в виде 64 hex-символов");
            }
        }
        return List.copyOf(errors);
    }

    public String toXml(String operation) {
        if (operation == null || operation.isBlank()) {
            throw new IllegalArgumentException("operation must not be blank");
        }
        Document document = XmlSupport.document();
        Element root = root(document, operation);
        appendRegistrationPurpose(document, root);
        appendDigitalSignatures(document, root);
        document.appendChild(root);
        return XmlSupport.serialize(root);
    }

    public String toResponseXml() {
        Document document = XmlSupport.document();
        Element root = root(document, "infData");
        appendRegistrationPurpose(document, root);
        appendSignatureHashes(document, root);
        document.appendChild(root);
        return XmlSupport.serialize(root);
    }

    private void appendRegistrationPurpose(Document document, Element root) {
        if (registrationPurpose != null) {
            append(document, root, "kz-law-ext:registration-purpose", registrationPurpose);
        }
    }

    private void appendDigitalSignatures(Document document, Element root) {
        if (digitalSignatures.isEmpty()) {
            return;
        }
        Element signatures = append(document, root, "kz-law-ext:digitalSignatures", null);
        for (DigitalSignature signature : digitalSignatures) {
            Element item = append(document, signatures, "kz-law-ext:digitalSignature", null);
            item.setAttribute("actionType", nullToEmpty(signature.actionType()));
            item.setAttribute("docSpecAlg", nullToEmpty(signature.docSpecAlg()));
            item.setAttribute("signerRole", nullToEmpty(signature.signerRole()));
            append(document, item, "kz-law-ext:signatureValue", signature.signatureValue());
        }
    }

    private void appendSignatureHashes(Document document, Element root) {
        if (signatureHashes.isEmpty()) {
            return;
        }
        Element signatures = append(document, root, "kz-law-ext:digitalSignatures", null);
        for (SignatureHash hash : signatureHashes) {
            Element item = append(document, signatures, "kz-law-ext:signatureHash", hash.value());
            item.setAttribute("actionType", hash.actionType());
            item.setAttribute("docSpecAlg", hash.docSpecAlg());
            item.setAttribute("signerRole", hash.signerRole());
        }
    }

    private static void validateSignature(DigitalSignature signature, List<String> errors) {
        if (!Kz2026Spec.REGISTRANT_IDENTITY_ACTION.equals(signature.actionType())) {
            errors.add("Недопустимый actionType цифровой подписи: " + signature.actionType());
        }
        if (blank(signature.docSpecAlg()) || blank(signature.signerRole())
                || blank(signature.signatureValue())) {
            errors.add("digitalSignature требует docSpecAlg, signerRole и signatureValue");
        }
        if (!blank(signature.signatureValue())) {
            try {
                Base64.getDecoder().decode(signature.signatureValue());
            } catch (IllegalArgumentException e) {
                errors.add("signatureValue должен быть валидным Base64");
            }
        }
        if (!SIGNER_ROLES.contains(signature.signerRole())) {
            errors.add("Недопустимый signerRole цифровой подписи: " + signature.signerRole());
        }
    }

    private static Element root(Document document, String localName) {
        Element root = XmlSupport.element(document, Kz2026Spec.LAW_EXTENSION_NAMESPACE,
                "kz-law-ext:" + localName);
        root.setAttributeNS(Kz2026Spec.XMLNS_NAMESPACE, "xmlns:kz-law-ext",
                Kz2026Spec.LAW_EXTENSION_NAMESPACE);
        return root;
    }

    private static Element append(Document document, Element parent, String name, String value) {
        Element child = document.createElementNS(Kz2026Spec.LAW_EXTENSION_NAMESPACE, name);
        if (value != null) {
            child.setTextContent(value);
        }
        parent.appendChild(child);
        return child;
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    public record DigitalSignature(String actionType, String docSpecAlg,
                                   String signerRole, String signatureValue) {
    }

    public record SignatureHash(String actionType, String docSpecAlg,
                                String signerRole, String value) {
        public SignatureHash {
            Objects.requireNonNull(actionType, "actionType");
            Objects.requireNonNull(docSpecAlg, "docSpecAlg");
            Objects.requireNonNull(signerRole, "signerRole");
            Objects.requireNonNull(value, "value");
        }
    }
}
