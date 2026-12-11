package kz.kaznic.eppclient.profile.v1;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import kz.kaznic.eppclient.profile.v1.Transliterator.Language;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Russian and Kazakh tables of the registry transliteration rules. */
class TransliteratorTest {
    private static final String RUSSIAN_ALPHABET = "абвгдеёжзийклмнопрстуфхцчшщъыьэюя";
    private static final String KAZAKH_ALPHABET = RUSSIAN_ALPHABET + "әғқңөұүһі";

    @ParameterizedTest
    @CsvSource({
        "Щука, Shchuka",
        "Жанна, Zhanna",
        "Объявление, Obiavlenie",
        "Ёлка, Elka",
        "Юрий Цой, Iurii Tsoi",
        "ХАН, KhAN",
        "'ул. Абая, 10', 'ul. Abaia, 10'"
    })
    void russianTable(String source, String expected) {
        assertEquals(expected, Transliterator.transliterate(source, Language.RU));
    }

    @ParameterizedTest
    @CsvSource({
        "Қазақстан, Qazaqstan",
        "Әлия, Älia",
        "Ілияс, Ilias",
        "Өскемен, Öskemen",
        "Ұлы Үй, Ūly Üi",
        "Шыңғыс, Şyñğys",
        "Иван, İvan",
        "Яблоко, İabloko",
        "ИЯ, İa",
        "Мария, Maria",
        "Джамбул, Jambul",
        "Анна, Ana",
        "Алла, Ala",
        "Жаммат, Jamat"
    })
    void kazakhTableWithItsPreprocessingRules(String source, String expected) {
        assertEquals(expected, Transliterator.transliterate(source, Language.KK));
    }

    @Test
    void languageIsDetectedFromKazakhLetters() {
        assertEquals(Language.KK, Transliterator.detect("Қазақстан"));
        assertEquals(Language.KK, Transliterator.detect("ҮЙ"));
        assertEquals(Language.RU, Transliterator.detect("Россия"));
        assertEquals(Language.RU, Transliterator.detect("Abai"));
        assertEquals("Qazaqstan", Transliterator.transliterate("Қазақстан"));
        assertEquals("Rossiia", Transliterator.transliterate("Россия"));
    }

    @Test
    void emptyAndNullInput() {
        assertEquals("", Transliterator.transliterate(null, Language.RU));
        assertEquals("", Transliterator.transliterate("", Language.KK));
        assertEquals("Abai 10", Transliterator.transliterate("Abai 10"));
    }

    @Test
    void everyLetterOfBothTablesBecomesLatin() {
        for (String text :
                new String[] {
                    RUSSIAN_ALPHABET, RUSSIAN_ALPHABET.toUpperCase(java.util.Locale.ROOT)
                }) {
            String latin = Transliterator.transliterate(text, Language.RU);
            assertTrue(Transliterator.isLatin(latin), latin);
            assertFalse(Transliterator.containsCyrillic(latin), latin);
        }
        for (String text :
                new String[] {
                    KAZAKH_ALPHABET, KAZAKH_ALPHABET.toUpperCase(java.util.Locale.ROOT)
                }) {
            String latin = Transliterator.transliterate(text, Language.KK);
            assertTrue(Transliterator.isLatin(latin), latin);
            assertFalse(Transliterator.containsCyrillic(latin), latin);
        }
    }

    @Test
    void latinScriptCheck() {
        assertTrue(Transliterator.isLatin(null));
        assertTrue(Transliterator.isLatin("Äliia Ğ ş ı İ ñ, 123 - ok!"));
        assertFalse(Transliterator.isLatin("Abai д"));
        assertFalse(Transliterator.isLatin("Ω"));
        assertTrue(Transliterator.containsCyrillic("Abai д"));
        assertFalse(Transliterator.containsCyrillic(null));
        assertFalse(Transliterator.containsCyrillic("Abai 10"));
    }
}
