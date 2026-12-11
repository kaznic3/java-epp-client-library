package kz.kaznic.eppclient.profile.v1;

import java.util.Map;

/**
 * Cyrillic to Latin transliteration required by the registry for every text field of a contact
 * except the {@code loc} postal form (appendix 1, files translit_ru.txt and translit_kk.txt,
 * release 01.06.2026).
 *
 * <p>Russian rules: one table; multi-letter outputs (Zh, Kh, Ts, Ch, Sh, Shch, Iu, Ia) keep an
 * upper case only on their first letter. Kazakh rules: the table includes the Kazakh letters and,
 * before the table is applied, «дж» becomes «ж», the «и» of «ия»/«ию» is dropped, and the doubled
 * consonants «мм», «нн», «лл» are reduced to one letter. Ь and Ъ are removed by both tables;
 * characters outside the tables (Latin letters, digits, punctuation) are kept.
 */
public final class Transliterator {
    /** Transliteration table to apply. */
    public enum Language {
        /** Russian table (translit_ru.txt). */
        RU,
        /** Kazakh table with its pre-processing rules (translit_kk.txt). */
        KK
    }

    private static final Map<Character, String> RU =
            Map.ofEntries(
                    Map.entry('а', "a"),
                    Map.entry('б', "b"),
                    Map.entry('в', "v"),
                    Map.entry('г', "g"),
                    Map.entry('д', "d"),
                    Map.entry('е', "e"),
                    Map.entry('ё', "e"),
                    Map.entry('ж', "zh"),
                    Map.entry('з', "z"),
                    Map.entry('и', "i"),
                    Map.entry('й', "i"),
                    Map.entry('к', "k"),
                    Map.entry('л', "l"),
                    Map.entry('м', "m"),
                    Map.entry('н', "n"),
                    Map.entry('о', "o"),
                    Map.entry('п', "p"),
                    Map.entry('р', "r"),
                    Map.entry('с', "s"),
                    Map.entry('т', "t"),
                    Map.entry('у', "u"),
                    Map.entry('ф', "f"),
                    Map.entry('х', "kh"),
                    Map.entry('ц', "ts"),
                    Map.entry('ч', "ch"),
                    Map.entry('ш', "sh"),
                    Map.entry('щ', "shch"),
                    Map.entry('ы', "y"),
                    Map.entry('э', "e"),
                    Map.entry('ю', "iu"),
                    Map.entry('я', "ia"),
                    Map.entry('ь', ""),
                    Map.entry('ъ', ""));

    /** Lower-case outputs; the upper-case forms are listed in {@link #KK_UPPER} where special. */
    private static final Map<Character, String> KK =
            Map.ofEntries(
                    Map.entry('ә', "ä"),
                    Map.entry('ғ', "ğ"),
                    Map.entry('қ', "q"),
                    Map.entry('ң', "ñ"),
                    Map.entry('ө', "ö"),
                    Map.entry('ұ', "ū"),
                    Map.entry('ү', "ü"),
                    Map.entry('і', "ı"),
                    Map.entry('һ', "h"),
                    Map.entry('а', "a"),
                    Map.entry('б', "b"),
                    Map.entry('в', "v"),
                    Map.entry('г', "g"),
                    Map.entry('д', "d"),
                    Map.entry('е', "e"),
                    Map.entry('ё', "ö"),
                    Map.entry('ж', "j"),
                    Map.entry('з', "z"),
                    Map.entry('и', "i"),
                    Map.entry('й', "i"),
                    Map.entry('к', "k"),
                    Map.entry('л', "l"),
                    Map.entry('м', "m"),
                    Map.entry('н', "n"),
                    Map.entry('о', "o"),
                    Map.entry('п', "p"),
                    Map.entry('р', "r"),
                    Map.entry('с', "s"),
                    Map.entry('т', "t"),
                    Map.entry('у', "u"),
                    Map.entry('ф', "f"),
                    Map.entry('х', "h"),
                    Map.entry('ц', "s"),
                    Map.entry('ч', "ch"),
                    Map.entry('ш', "ş"),
                    Map.entry('щ', "ş"),
                    Map.entry('ы', "y"),
                    Map.entry('э', "e"),
                    Map.entry('ю', "iu"),
                    Map.entry('я', "ia"),
                    Map.entry('ь', ""),
                    Map.entry('ъ', ""));

    /** Kazakh upper-case forms that are not a plain capitalization (І→I, И/Й→İ, Ю→İu, Я→İa). */
    private static final Map<Character, String> KK_UPPER =
            Map.of('і', "I", 'и', "İ", 'й', "İ", 'ю', "İu", 'я', "İa");

    private static final String KAZAKH_LETTERS = "әғқңөұүһіӘҒҚҢӨҰҮҺІ";

    private Transliterator() {}

    /**
     * Kazakh when the text contains a letter specific to the Kazakh alphabet, else Russian.
     *
     * @param text non-null text to inspect
     * @return detected table
     */
    public static Language detect(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (KAZAKH_LETTERS.indexOf(text.charAt(i)) >= 0) return Language.KK;
        }
        return Language.RU;
    }

    /**
     * Transliterates with the table chosen by {@link #detect(String)}.
     *
     * @param text non-null text to transliterate
     * @return Latin text; characters outside the table are kept
     */
    public static String transliterate(String text) {
        return transliterate(text, detect(text));
    }

    /**
     * Transliterates with an explicit table.
     *
     * @param text text to transliterate; null yields an empty string
     * @param language table to apply
     * @return Latin text; characters outside the table are kept
     */
    public static String transliterate(String text, Language language) {
        if (text == null || text.isEmpty()) return text == null ? "" : text;
        return language == Language.KK ? kazakh(text) : russian(text);
    }

    /**
     * True when the text has a Cyrillic letter that must be transliterated.
     *
     * @param text text to inspect, or null
     * @return true when a Cyrillic letter is present
     */
    public static boolean containsCyrillic(String text) {
        return text != null
                && text.codePoints()
                        .anyMatch(
                                c ->
                                        Character.isLetter(c)
                                                && Character.UnicodeScript.of(c)
                                                        == Character.UnicodeScript.CYRILLIC);
    }

    /**
     * True when every letter of the text is in the Latin script; digits, spaces and punctuation are
     * allowed. Letters such as Ä, Ğ, Ñ, Ş, ı that the Kazakh table produces are Latin.
     *
     * @param text text to inspect; null counts as Latin
     * @return true when no letter is outside the Latin script
     */
    public static boolean isLatin(String text) {
        return text == null
                || text.codePoints()
                        .filter(Character::isLetter)
                        .allMatch(
                                c ->
                                        Character.UnicodeScript.of(c)
                                                == Character.UnicodeScript.LATIN);
    }

    private static String russian(String text) {
        StringBuilder result = new StringBuilder(text.length() + 8);
        for (int i = 0; i < text.length(); i++) {
            char source = text.charAt(i);
            char lower = Character.toLowerCase(source);
            String mapped = RU.get(lower);
            if (mapped == null) result.append(source);
            else result.append(Character.isUpperCase(source) ? capitalize(mapped) : mapped);
        }
        return result.toString();
    }

    private static String kazakh(String text) {
        String prepared = collapseDoubles(replaceDzh(text));
        StringBuilder result = new StringBuilder(prepared.length() + 8);
        boolean carryUpper = false;
        for (int i = 0; i < prepared.length(); i++) {
            char source = prepared.charAt(i);
            char lower = Character.toLowerCase(source);
            boolean upper = Character.isUpperCase(source) || carryUpper;
            carryUpper = false;
            if (lower == 'и' && i + 1 < prepared.length()) {
                char next = Character.toLowerCase(prepared.charAt(i + 1));
                if (next == 'я' || next == 'ю') {
                    // «ия»/«ию»: drop the «и»; its case moves to the following letter.
                    carryUpper = upper;
                    continue;
                }
            }
            String mapped = KK.get(lower);
            if (mapped == null) {
                result.append(source);
            } else if (upper) {
                String special = KK_UPPER.get(lower);
                result.append(special != null ? special : capitalize(mapped));
            } else {
                result.append(mapped);
            }
        }
        return result.toString();
    }

    /** «дж» (any case) becomes «ж», keeping the case of «д». */
    private static String replaceDzh(String text) {
        StringBuilder result = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char current = text.charAt(i);
            if (Character.toLowerCase(current) == 'д'
                    && i + 1 < text.length()
                    && Character.toLowerCase(text.charAt(i + 1)) == 'ж') {
                result.append(Character.isUpperCase(current) ? 'Ж' : 'ж');
                i++;
            } else {
                result.append(current);
            }
        }
        return result.toString();
    }

    /** «мм», «нн», «лл» (any case) become one letter, keeping the case of the first. */
    private static String collapseDoubles(String text) {
        StringBuilder result = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char current = text.charAt(i);
            char lower = Character.toLowerCase(current);
            result.append(current);
            if ((lower == 'м' || lower == 'н' || lower == 'л')
                    && i + 1 < text.length()
                    && Character.toLowerCase(text.charAt(i + 1)) == lower) {
                i++;
            }
        }
        return result.toString();
    }

    private static String capitalize(String value) {
        if (value.isEmpty()) return value;
        return Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }
}
