package kz.kaznic.eppclient.profile.v1;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import kz.kaznic.eppclient.command.ContactCreate;
import kz.kaznic.eppclient.command.PostalInfo;
import kz.kaznic.eppclient.command.ResidenceDetails;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Registry rules applied before a command is encoded. */
class KzValidationTest {
    private final CommandFactory commands = new Profile().commands();

    private ContactCreate.Builder contact() {
        return commands.contactCreate()
                .id("reg-001")
                .name("Ivan Petrov")
                .street("Abai 10")
                .city("Almaty")
                .country("KZ")
                .email("ivan@example.kz")
                .authInfo("Auth-Secret-71");
    }

    @ParameterizedTest
    @ValueSource(strings = {"example.kz", "a.b.example.kz", "xn--e1afmkfd.xn--80ao21a"})
    void namesInTheRegistryZonesAreAccepted(String name) {
        assertDoesNotThrow(() -> Validation.zone(name));
    }

    @ParameterizedTest
    @ValueSource(strings = {"example.com", "examplekz.com", "example.kz.com", "xn--80ao21a.ru"})
    void namesOutsideTheZonesAreRejected(String name) {
        IllegalArgumentException failure =
                assertThrows(IllegalArgumentException.class, () -> Validation.zone(name));

        assertTrue(failure.getMessage().contains(".kz and .қаз"), failure.getMessage());
    }

    @Test
    void everyDomainCommandIsZoneChecked() {
        var check = commands.domainCheck().name("example.kz").name("example.com").build();
        var info = commands.domainInfo().name("example.com").build();
        var delete = commands.domainDelete().name("example.org").build();

        assertThrows(IllegalArgumentException.class, () -> commands.validate(check));
        assertThrows(IllegalArgumentException.class, () -> commands.validate(info));
        assertThrows(IllegalArgumentException.class, () -> commands.validate(delete));
        assertDoesNotThrow(() -> commands.validate(commands.poll().request().build()));
        assertDoesNotThrow(
                () -> commands.validate(commands.hostCreate().name("ns1.example.com").build()));
    }

    @Test
    void domainCreateNeedsARegistrantAndTwoNameservers() {
        var withoutRegistrant =
                commands.domainCreate().name("example.kz").authInfo("Auth-Secret-71").build();
        var oneNameserver =
                commands.domainCreate()
                        .name("example.kz")
                        .registrant("reg-001")
                        .nameserver("ns1.example.kz")
                        .authInfo("Auth-Secret-71")
                        .build();
        var valid =
                commands.domainCreate()
                        .name("example.kz")
                        .registrant("reg-001")
                        .nameserver("ns1.example.kz")
                        .nameserver("ns2.example.net")
                        .authInfo("Auth-Secret-71")
                        .build();

        assertEquals(
                "The registry requires a registrant for domain:create",
                assertThrows(
                                IllegalArgumentException.class,
                                () -> Validation.validate(withoutRegistrant))
                        .getMessage());
        assertThrows(IllegalArgumentException.class, () -> Validation.validate(oneNameserver));
        assertDoesNotThrow(() -> Validation.validate(valid));
    }

    @Test
    void cyrillicContactTextIsRejectedWithATransliterationHint() {
        ContactCreate create = contact().name("Иван Петров").build();

        IllegalArgumentException failure =
                assertThrows(IllegalArgumentException.class, () -> Validation.validate(create));

        assertTrue(failure.getMessage().startsWith("Field name must be written in Latin"));
        assertTrue(failure.getMessage().endsWith("suggested: Ivan Petrov"), failure.getMessage());
    }

    @Test
    void cyrillicIsAllowedOnlyInTheLocalPostalForm() {
        PostalInfo local =
                new PostalInfo("loc", "Иван", null, List.of("Абая 10"), "Алматы", null, null, "KZ");
        ContactCreate create = contact().localPostalInfo(local).build();
        var updateLocal = commands.contactUpdate().id("reg-001").postalInfo(local).build();
        var updateInternational =
                commands.contactUpdate()
                        .id("reg-001")
                        .postalInfo(
                                new PostalInfo(
                                        "int", "Ivan", null, List.of(), "Алматы", null, null, "KZ"))
                        .build();

        assertDoesNotThrow(() -> Validation.validate(create));
        assertDoesNotThrow(() -> Validation.validate(updateLocal));
        assertTrue(
                assertThrows(
                                IllegalArgumentException.class,
                                () -> Validation.validate(updateInternational))
                        .getMessage()
                        .contains("Field city"));
    }

    @Test
    void residenceDetailsFollowTheIdentifierRules() {
        ContactCreate badCreate =
                contact().residenceDetails(new ResidenceDetails("KZ", "IIN", "12345")).build();
        var badUpdate =
                commands.contactUpdate()
                        .id("reg-001")
                        .residenceDetails(new ResidenceDetails("KZ", "PASSPORT", "N1234567"))
                        .build();
        ContactCreate good =
                contact()
                        .residenceDetails(new ResidenceDetails("KZ", "BIN", "123456789012"))
                        .build();

        assertThrows(IllegalArgumentException.class, () -> Validation.validate(badCreate));
        assertThrows(IllegalArgumentException.class, () -> Validation.validate(badUpdate));
        assertDoesNotThrow(() -> Validation.validate(good));
    }

    @Test
    void cyrillicEmailIsRejected() {
        var update = commands.contactUpdate().id("reg-001").email("иван@example.kz").build();

        assertTrue(
                assertThrows(IllegalArgumentException.class, () -> Validation.validate(update))
                        .getMessage()
                        .contains("Field email"));
    }
}
