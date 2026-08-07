package kz.nic.epp.kz2026.contact;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KzContactValidatorTest {
    @Test
    void validatesKzRegistrantIdentityAndLatinFields() {
        var validator = new KzContactValidator();
        var valid = new ContactData("AO TEST", "",
                new ResidenceDetails("KZ", "BIN", "123456789012"), true);
        assertTrue(validator.validate(valid).valid());

        var invalid = new ContactData("АО ТЕСТ", "",
                new ResidenceDetails("KZ", "BIN", "123"), true);
        assertFalse(validator.validate(invalid).valid());
    }

    @Test
    void implementsPublishedTransliterationExamples() {
        assertTrue(Transliterator.kazakh("Колледж").contains("Kolej"));
        assertTrue(Transliterator.russian("Журнал").startsWith("Zh"));
    }

    @Test
    void allowsCyrillicInLocalPostalInfo() {
        var local = ContactData.local("АО ТЕСТ", "", null, false);
        assertTrue(new KzContactValidator().validate(local).valid());
    }
}
