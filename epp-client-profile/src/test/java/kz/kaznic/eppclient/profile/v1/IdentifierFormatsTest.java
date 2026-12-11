package kz.kaznic.eppclient.profile.v1;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import kz.kaznic.eppclient.command.ResidenceDetails;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** BIN/IIN rules for Kazakhstan residents and advisory formats of other countries. */
class IdentifierFormatsTest {
    private static ResidenceDetails residence(String country, String type, String value) {
        return new ResidenceDetails(country, type, value);
    }

    @ParameterizedTest
    @CsvSource({"KZ,IIN,880101300123", "KZ,BIN,990340000123", "RU,INN,7707083893", "FR,SIREN,x"})
    void validIdentifiersPass(String country, String type, String value) {
        assertDoesNotThrow(() -> IdentifierFormats.validate(residence(country, type, value)));
    }

    @ParameterizedTest
    @CsvSource({
        "KZ,IIN,88010130012",
        "KZ,IIN,8801013001234",
        "KZ,IIN,88010130012A",
        "KZ,PASSPORT,880101300123",
        "RU,TAX1,7707083893"
    })
    void invalidIdentifiersAreRejected(String country, String type, String value) {
        assertThrows(
                IllegalArgumentException.class,
                () -> IdentifierFormats.validate(residence(country, type, value)));
    }

    @Test
    void schemaLimitsApplyToEveryCountry() {
        assertThrows(
                IllegalArgumentException.class,
                () -> IdentifierFormats.validate(residence("FR", "A".repeat(21), "1")));
        assertThrows(
                IllegalArgumentException.class,
                () -> IdentifierFormats.validate(residence("FR", "ID", "x".repeat(51))));
        assertThrows(
                IllegalArgumentException.class,
                () -> IdentifierFormats.validate(residence("FR", "ID", "a\tb")));
        assertDoesNotThrow(() -> IdentifierFormats.validate(residence("FR", "ID", "x".repeat(50))));
    }

    @Test
    void residenceDetailsNormaliseCase() {
        ResidenceDetails details = residence(" kz ", " iin ", " 880101300123 ");

        assertEquals("KZ", details.country());
        assertEquals("IIN", details.externalIdType());
        assertEquals("880101300123", details.externalIdValue());
        assertThrows(IllegalArgumentException.class, () -> residence("KAZ", "IIN", "1"));
    }

    @Test
    void advisoryIsSilentForKazakhstanUnknownCountriesAndMatchingValues() {
        assertEquals(Optional.empty(), IdentifierFormats.advisory(residence("KZ", "IIN", "1")));
        assertEquals(Optional.empty(), IdentifierFormats.advisory(residence("FR", "ID", "x")));
        assertEquals(
                Optional.empty(),
                IdentifierFormats.advisory(residence("RU", "INN", "770708389312")));
        assertEquals(
                Optional.empty(),
                IdentifierFormats.advisory(residence("US", "SSN", "123-45-6789")));
    }

    @Test
    void advisoryNamesTheExpectedTypes() {
        String hint =
                IdentifierFormats.advisory(residence("RU", "PASSPORT", "4500123456")).orElseThrow();

        assertTrue(hint.contains("[INN]"), hint);
    }

    @Test
    void advisoryDescribesTheExpectedFormat() {
        String hint = IdentifierFormats.advisory(residence("DE", "VAT", "123456789")).orElseThrow();

        assertTrue(hint.contains("DE"), hint);
        assertTrue(hint.contains("Префикс DE + 9 цифр"), hint);
    }

    @Test
    void referenceGuideCoversTenCountries() {
        assertEquals(10, IdentifierFormats.REFERENCES.size());
        assertEquals("KZ", IdentifierFormats.REFERENCES.getFirst().country());
        assertTrue(
                IdentifierFormats.REFERENCES.stream()
                        .filter(reference -> reference.country().equals("CN"))
                        .findFirst()
                        .orElseThrow()
                        .pattern()
                        .matcher("91350100M000100Y43")
                        .matches());
    }
}
