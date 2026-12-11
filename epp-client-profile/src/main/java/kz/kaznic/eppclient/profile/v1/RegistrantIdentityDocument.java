package kz.kaznic.eppclient.profile.v1;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.Objects;
import kz.kaznic.eppclient.command.ResidenceDetails;
import kz.kaznic.eppclient.response.ContactInfoResult;
import kz.kaznic.eppclient.response.DomainInfoResult;

/**
 * Plain-text document of algorithm DOC-SPEC-REGISTRANT-IDENTITY-CONFIRMATION-V1 (registry release
 * 01.06.2026). The registrant signs exactly these UTF-8 bytes (no BOM, LF line breaks, no line
 * break at the end) with a detached CAdES-T signature; the registry rebuilds the same text from the
 * domain and registrant data and verifies the signature against it.
 *
 * <p>The normative template is specified in section 4. The reference example in section 5 differs
 * in two places: the Russian title ends with "РЕГИСТРАНТА", and one blank line contains two spaces.
 * The implementation follows the normative template used by the server to reconstruct the text.
 *
 * @param domainName domain name, lower-cased
 * @param domainCreationTime domain crDate exactly as the server returned it
 * @param registrantName registrant's full name; may be empty when the organization is given
 * @param registrantOrg registrant's organization; may be empty when the name is given
 * @param country residence country of the registrant, upper-cased
 * @param externalIdType type of the registrant's identifier, such as IIN or BIN, upper-cased
 * @param externalIdValue the registrant's identifier
 */
public record RegistrantIdentityDocument(
        String domainName,
        String domainCreationTime,
        String registrantName,
        String registrantOrg,
        String country,
        String externalIdType,
        String externalIdValue) {
    /**
     * The registry's normative template, verbatim: the server rebuilds this exact text to verify
     * the signature, so its wording (the registry's name included) must not be changed here.
     */
    static final String TEMPLATE =
            """
            [KK] ТІРКЕУШІНІҢ ТІРКЕУ ДЕРЕКТЕРІН РАСТАУ ТУРАЛЫ ӨТІНІШ

            Осы өтініш арқылы мен көрсетілген домендік атаудың тіркеу деректерінің өзектілігі мен дұрыстығын Қазақстан интернет
            сегментіндегі домендік атауларды тіркеу, пайдалану және бөлу қағидаларына сәйкес толық растаймын.

            ОПЕРАЦИЯ ТУРАЛЫ ДЕРЕКТЕР:
            ---------------------------------------------------------------------------
            * Домендік атау: {domain-name}
            * Құрылған күні: {domain-creation-time}
            * Тіркеуші (Т.А.Ә.): {registrant-name}
            * Ұйым: {registrant-org}
            * Ел: {registrant-residencedetails-country}
            * Құжат түрі: {registrant-residencedetails-externalidtype}
            * Құжат нөмірі: {registrant-residencedetails-externalidvalue}

            Бұл құжат Қазақстандық торап ақпарат орталығына (KazNIC) жіберуге арналған.

            KazNIC. Барлық құқықтар қорғалған.


            [RU] ЗАЯВЛЕНИЕ НА ПОДТВЕРЖДЕНИЕ РЕГИСТРАЦИОННЫХ ДАННЫХ

            Настоящим действием я в полной мере подтверждаю актуальность и достоверность регистрационных данных указанного
            доменного имени в соответствии с Правилами регистрации, пользования и распределения доменных имен в пространстве
            казахстанского сегмента Интернета.

            ДАННЫЕ ОПЕРАЦИИ:
            ---------------------------------------------------------------------------
            * Доменное имя: {domain-name}
            * Дата создания: {domain-creation-time}
            * Регистрант (ФИО): {registrant-name}
            * Организация: {registrant-org}
            * Страна: {registrant-residencedetails-country}
            * Тип документа: {registrant-residencedetails-externalidtype}
            * Номер документа: {registrant-residencedetails-externalidvalue}

            Данный документ предназначен для отправки в Казахстанский центр сетевой информации (KazNIC).

            KazNIC. Все права защищены.""";

    /**
     * Trims the values, lower-cases the domain and upper-cases country and identifier type.
     *
     * @throws IllegalArgumentException if a required value is blank, or both name and organization
     *     are blank
     */
    public RegistrantIdentityDocument {
        domainName = required(domainName, "domain-name").toLowerCase(Locale.ROOT);
        domainCreationTime = required(domainCreationTime, "domain-creation-time");
        registrantName = registrantName == null ? "" : registrantName;
        registrantOrg = registrantOrg == null ? "" : registrantOrg;
        if (registrantName.isBlank() && registrantOrg.isBlank())
            throw new IllegalArgumentException("registrant name or org is required");
        country = required(country, "registrant-residencedetails-country").toUpperCase(Locale.ROOT);
        externalIdType =
                required(externalIdType, "registrant-residencedetails-externalidtype")
                        .toUpperCase(Locale.ROOT);
        externalIdValue = required(externalIdValue, "registrant-residencedetails-externalidvalue");
    }

    /**
     * Builds the document from domain:info and the registrant's contact:info. The creation time is
     * the crDate text exactly as the server returned it.
     *
     * @param domain domain:info data of the domain to confirm
     * @param registrant contact:info data of the domain's registrant
     * @return document to be signed by the registrant
     * @throws NullPointerException if an argument is null
     * @throws IllegalArgumentException if the contact is not the registrant of the domain or has no
     *     residence details
     */
    public static RegistrantIdentityDocument of(
            DomainInfoResult domain, ContactInfoResult registrant) {
        Objects.requireNonNull(domain, "domain");
        Objects.requireNonNull(registrant, "registrant");
        if (!domain.registrant().equals(registrant.id()))
            throw new IllegalArgumentException(
                    "Contact "
                            + registrant.id()
                            + " is not the registrant of "
                            + domain.name()
                            + " ("
                            + domain.registrant()
                            + ")");
        ResidenceDetails residence = registrant.residenceDetails();
        if (residence == null)
            throw new IllegalArgumentException(
                    "Registrant " + registrant.id() + " has no residenceDetails");
        return new RegistrantIdentityDocument(
                domain.name(),
                domain.createdAtText(),
                registrant.name(),
                registrant.organization(),
                residence.country(),
                residence.externalIdType(),
                residence.externalIdValue());
    }

    /**
     * The document text with LF line breaks and no final line break.
     *
     * @return filled template
     */
    public String text() {
        return TEMPLATE.replace("{domain-name}", domainName)
                .replace("{domain-creation-time}", domainCreationTime)
                .replace("{registrant-name}", registrantName)
                .replace("{registrant-org}", registrantOrg)
                .replace("{registrant-residencedetails-country}", country)
                .replace("{registrant-residencedetails-externalidtype}", externalIdType)
                .replace("{registrant-residencedetails-externalidvalue}", externalIdValue);
    }

    /**
     * UTF-8 bytes without BOM: exactly what has to be signed.
     *
     * @return new array with the encoded text
     */
    public byte[] bytes() {
        return text().getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Creates a new document; an existing file or symbolic link is never overwritten.
     *
     * @param file path of the file to create
     * @throws java.nio.file.FileAlreadyExistsException if the file already exists
     * @throws IOException if the file cannot be written
     */
    public void writeNew(Path file) throws IOException {
        Files.write(file, bytes(), StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
    }

    /**
     * Describes the document for diagnostics; the registrant's identifier is masked, as elsewhere
     * in the library. {@link #text()} and {@link #bytes()} keep the full value for signing.
     *
     * @return the components with {@code externalIdValue=***}
     */
    @Override
    public String toString() {
        return "RegistrantIdentityDocument[domainName="
                + domainName
                + ", domainCreationTime="
                + domainCreationTime
                + ", registrantName="
                + registrantName
                + ", registrantOrg="
                + registrantOrg
                + ", country="
                + country
                + ", externalIdType="
                + externalIdType
                + ", externalIdValue=***]";
    }

    private static String required(String value, String name) {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException(name + " is required");
        return value.trim();
    }
}
