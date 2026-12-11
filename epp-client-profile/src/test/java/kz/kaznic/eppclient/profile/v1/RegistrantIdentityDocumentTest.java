package kz.kaznic.eppclient.profile.v1;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import kz.kaznic.eppclient.EppReply;
import kz.kaznic.eppclient.EppResult;
import kz.kaznic.eppclient.command.ResidenceDetails;
import kz.kaznic.eppclient.response.ContactInfoResult;
import kz.kaznic.eppclient.response.DomainInfoResult;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The document a registrant signs, and masking of the identifier in diagnostic text. */
class RegistrantIdentityDocumentTest {
    private static final String IIN = "880101300123";

    private static RegistrantIdentityDocument document() {
        return new RegistrantIdentityDocument(
                " Example.KZ ", "2020-01-02T03:04:05.6Z", "Ivan Petrov", "", " kz ", " iin ", IIN);
    }

    private static DomainInfoResult domain(String registrant) {
        return new DomainInfoResult(
                "example.kz",
                "D1-KZ",
                List.of("ok"),
                registrant,
                List.of(),
                List.of(),
                List.of(),
                "registrar",
                Instant.parse("2020-01-02T03:04:05.600Z"),
                null,
                null,
                null,
                "2020-01-02T03:04:05.6Z",
                null,
                List.of(),
                List.of());
    }

    private static ContactInfoResult contact(String id, ResidenceDetails residence) {
        return new ContactInfoResult(
                id,
                "C1-KZ",
                "Test Registrant",
                "",
                List.of("Street 1"),
                "Almaty",
                "",
                "050000",
                "KZ",
                "+7.7001234567",
                "",
                "registrant@example.kz",
                residence);
    }

    @Test
    void componentsAreNormalised() {
        RegistrantIdentityDocument document = document();

        assertEquals("example.kz", document.domainName());
        assertEquals("KZ", document.country());
        assertEquals("IIN", document.externalIdType());
        assertEquals(IIN, document.externalIdValue());
    }

    @Test
    void textFillsEveryPlaceholderOfBothLanguages() {
        String text = document().text();

        assertFalse(text.contains("{"), text);
        assertFalse(text.contains("\r"));
        assertFalse(text.endsWith("\n"));
        assertTrue(text.startsWith("[KK] "));
        assertTrue(text.endsWith("KazNIC. Все права защищены."));
        assertTrue(text.contains("* Домендік атау: example.kz\n"));
        assertTrue(text.contains("* Доменное имя: example.kz\n"));
        assertTrue(text.contains("* Дата создания: 2020-01-02T03:04:05.6Z\n"));
        assertTrue(text.contains("* Организация: \n"));
        assertEquals(2, text.split(IIN, -1).length - 1);
    }

    @Test
    @Disabled(
            "BUG: text() applies String.replace sequentially, so a placeholder inside an earlier"
                    + " value (e.g. a registrant name) is expanded again (RegistrantIdentityDocument"
                    + ".java:150)")
    void placeholdersInsideValuesAreNotExpanded() {
        var document =
                new RegistrantIdentityDocument(
                        "example.kz", "t", "Ivan {registrant-org}", "ACME", "KZ", "IIN", IIN);

        String text = document.text();

        assertTrue(text.contains("* Регистрант (ФИО): Ivan {registrant-org}\n"));
        assertFalse(text.contains("Ivan ACME"));
    }

    @Test
    void bytesAreUtf8WithoutBom() {
        byte[] bytes = document().bytes();

        assertEquals('[', bytes[0]);
        assertArrayEquals(document().text().getBytes(StandardCharsets.UTF_8), bytes);
    }

    @Test
    void toStringMasksTheIdentifier() {
        String text = document().toString();

        assertFalse(text.contains(IIN), text);
        assertTrue(text.endsWith("externalIdValue=***]"), text);
        assertTrue(text.contains("externalIdType=IIN"), text);
    }

    @Test
    void requiredValuesAreChecked() {
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        new RegistrantIdentityDocument(
                                "example.kz", "t", " ", null, "KZ", "IIN", IIN));
        assertThrows(
                IllegalArgumentException.class,
                () -> new RegistrantIdentityDocument(" ", "t", "Ivan", "", "KZ", "IIN", IIN));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        new RegistrantIdentityDocument(
                                "example.kz", "t", "", "Org", "KZ", "IIN", null));
        assertEquals(
                "",
                new RegistrantIdentityDocument("example.kz", "t", null, "Org", "KZ", "IIN", IIN)
                        .registrantName());
    }

    @Test
    void documentIsBuiltFromDomainAndRegistrantInfo() {
        var residence = new ResidenceDetails("KZ", "IIN", IIN);

        RegistrantIdentityDocument document =
                RegistrantIdentityDocument.of(domain("reg-001"), contact("reg-001", residence));

        assertEquals("2020-01-02T03:04:05.6Z", document.domainCreationTime());
        assertEquals("Test Registrant", document.registrantName());
        assertEquals(IIN, document.externalIdValue());
    }

    @Test
    void documentRequiresTheRegistrantWithResidenceDetails() {
        var residence = new ResidenceDetails("KZ", "IIN", IIN);

        IllegalArgumentException other =
                assertThrows(
                        IllegalArgumentException.class,
                        () ->
                                RegistrantIdentityDocument.of(
                                        domain("reg-001"), contact("adm-001", residence)));
        assertTrue(other.getMessage().contains("is not the registrant"), other.getMessage());
        assertThrows(
                IllegalArgumentException.class,
                () -> RegistrantIdentityDocument.of(domain("reg-001"), contact("reg-001", null)));
        assertThrows(
                NullPointerException.class,
                () -> RegistrantIdentityDocument.of(null, contact("reg-001", residence)));
    }

    @Test
    void writeNewNeverOverwrites(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("document.txt");

        document().writeNew(file);

        assertArrayEquals(document().bytes(), Files.readAllBytes(file));
        assertThrows(FileAlreadyExistsException.class, () -> document().writeNew(file));
    }

    // Port of ResidenceDetailsTest.

    @Test
    void residenceDetailsToStringMasksTheIdentifier() {
        ResidenceDetails residence = new ResidenceDetails("kz", "iin", IIN);

        assertEquals(
                "ResidenceDetails[country=KZ, externalIdType=IIN, externalIdValue=***]",
                residence.toString());
        assertEquals(IIN, residence.externalIdValue());
    }

    @Test
    void loggedContactInfoReplyDoesNotRevealTheIdentifier() {
        ContactInfoResult info = contact("contact-1", new ResidenceDetails("KZ", "IIN", IIN));
        var reply = new EppReply<>(new EppResult(1000, "Command completed successfully"), info, "");

        String text = reply.toString();

        assertFalse(text.contains(IIN), text);
        assertTrue(text.contains("externalIdValue=***"), text);
    }
}
