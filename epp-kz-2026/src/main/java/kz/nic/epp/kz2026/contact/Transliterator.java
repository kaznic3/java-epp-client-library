package kz.nic.epp.kz2026.contact;

import java.util.HashMap;
import java.util.Map;

public final class Transliterator {
    private static final Map<Character, String> RUSSIAN = map(
            "АA аa БB бb ВV вv ГG гg ДD дd ЕE еe ЁE ёe ЖZh жzh ЗZ зz ИI иi ЙI йi КK кk ЛL лl МM мm НN нn ОO оo ПP пp РR рr СS сs ТT тt УU уu ФF фf ХKh хkh ЦTs цts ЧCh чch ШSh шsh ЩShch щshch ЫY ыy ЭE эe ЮIu юiu ЯIa яia Ь ь Ъ ъ");
    private static final Map<Character, String> KAZAKH = map(
            "ӘÄ әä ҒĞ ғğ ҚQ қq ҢÑ ңñ ӨÖ өö ҰŪ ұū ҮÜ үü ІI іı ҺH һh АA аa БB бb ВV вv ГG гg ДD дd ЕE еe ЁÖ ёö ЖJ жj ЗZ зz Иİ иi Йİ йi КK кk ЛL лl МM мm НN нn ОO оo ПP пp РR рr СS сs ТT тt УU уu ФF фf ХH хh ЦS цs ЧCh чch ШŞ шş ЩŞ щş ЫY ыy ЭE эe Юİu юiu Яİa яia Ь ь Ъ ъ");

    private Transliterator() {
    }

    public static String russian(String value) {
        if (value == null) {
            return null;
        }
        return transliterate(value, RUSSIAN);
    }

    public static String kazakh(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.replace("ДЖ", "Ж").replace("Дж", "Ж")
                .replace("дж", "ж")
                .replaceAll("(?iu)ия$", "я")
                .replaceAll("(?iu)ию$", "ю");
        return collapseMnl(transliterate(normalized, KAZAKH));
    }

    public static boolean isLatinText(String value) {
        if (value == null) {
            return true;
        }
        return value.codePoints().allMatch(codePoint ->
                !Character.isLetter(codePoint)
                        || Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.LATIN);
    }

    private static String transliterate(String value, Map<Character, String> mapping) {
        StringBuilder output = new StringBuilder();
        value.chars().forEach(code -> output.append(mapping.getOrDefault((char) code, String.valueOf((char) code))));
        return output.toString();
    }

    private static String collapseMnl(String value) {
        StringBuilder output = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char current = value.charAt(i);
            output.append(current);
            if (i + 1 < value.length() && isMnl(current)
                    && Character.toLowerCase(current) == Character.toLowerCase(value.charAt(i + 1))) {
                i++;
            }
        }
        return output.toString();
    }

    private static boolean isMnl(char value) {
        return value == 'm' || value == 'M' || value == 'n' || value == 'N'
                || value == 'l' || value == 'L';
    }

    private static Map<Character, String> map(String pairs) {
        Map<Character, String> map = new HashMap<>();
        String[] tokens = pairs.split(" ");
        for (String token : tokens) {
            if (!token.isEmpty()) {
                map.put(token.charAt(0), token.substring(1));
            }
        }
        return Map.copyOf(map);
    }
}
