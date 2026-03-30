package cskj;

import java.util.Set;
import java.util.regex.Pattern;

public final class CaseConverter {
    /**
     * Classification constants — package-private for use by WordSplitter.
     */
    static final byte LOWER = 0;
    static final byte UPPER = 1;
    static final byte NUMBER = 2;
    static final byte WHITESPACE = 3;
    static final byte OTHER = 4;

    /**
     * Fast ASCII lookup table. Index by char value for chars 0–127.
     * Non-ASCII falls back to {@link #classifyChar(char)}.
     */
    private static final byte[] ASCII_CLASS = new byte[128];

    static {
        for (int i = 0; i < 128; i++) ASCII_CLASS[i] = OTHER;

        for (char c = 'a'; c <= 'z'; c++) ASCII_CLASS[c] = LOWER;
        for (char c = 'A'; c <= 'Z'; c++) ASCII_CLASS[c] = UPPER;
        for (char c = '0'; c <= '9'; c++) ASCII_CLASS[c] = NUMBER;

        ASCII_CLASS['-'] = WHITESPACE;
        ASCII_CLASS['_'] = WHITESPACE;
        ASCII_CLASS[' '] = WHITESPACE;
        ASCII_CLASS['\t'] = WHITESPACE;
        ASCII_CLASS['\n'] = WHITESPACE;
        ASCII_CLASS['\r'] = WHITESPACE;
        ASCII_CLASS['\f'] = WHITESPACE;
        ASCII_CLASS[0x0B] = WHITESPACE; // vertical tab (\o013)
    }

    /**
     * Classify a single character. Fast path for ASCII, fallback for Unicode.
     */
    static byte classifyChar(char c) {
        if (c < 128) return ASCII_CLASS[c];
        return OTHER;
    }

    /**
     * How to transform each character within a word.
     */
    enum WordCase {
        LOWER,
        UPPER,
        CAPITALIZE
    }

    private final WordCase firstWordCase;
    private final WordCase restWordCase;
    private final String separator;
    private final boolean isHttpHeaderCase;

    /**
     * HTTP header words that should be fully uppercased rather than capitalized.
     * Matches the original camel-snake-kebab set exactly.
     */
    private static final Set<String> HTTP_UPPER_WORDS = Set.of(
            "CSP", "ATT", "WAP", "IP", "HTTP", "CPU", "DNT", "SSL", "UA", "TE", "WWW", "XSS", "MD5"
    );

    private CaseConverter(WordCase firstWordCase,
                          WordCase restWordCase,
                          String separator,
                          boolean isHttpHeaderCase
    ) {
        this.firstWordCase = firstWordCase;
        this.restWordCase = restWordCase;
        this.separator = separator;
        this.isHttpHeaderCase = isHttpHeaderCase;
    }

    /**
     * {@code fooBar → foo-bar}
     */
    public static final CaseConverter KEBAB_CASE =
            new CaseConverter(
                    WordCase.LOWER,
                    WordCase.LOWER,
                    "-",
                    false
            );

    /**
     * {@code foo-bar → fooBar}
     */
    public static final CaseConverter CAMEL_CASE =
            new CaseConverter(
                    WordCase.LOWER,
                    WordCase.CAPITALIZE,
                    "",
                    false
            );

    /**
     * {@code fooBar → foo_bar}
     */
    public static final CaseConverter SNAKE_CASE =
            new CaseConverter(
                    WordCase.LOWER,
                    WordCase.LOWER,
                    "_",
                    false
            );

    /**
     * {@code foo-bar → FooBar}
     */
    public static final CaseConverter PASCAL_CASE =
            new CaseConverter(
                    WordCase.CAPITALIZE,
                    WordCase.CAPITALIZE,
                    "",
                    false
            );

    /**
     * {@code fooBar → FOO_BAR}
     */
    public static final CaseConverter SCREAMING_SNAKE_CASE =
            new CaseConverter(
                    WordCase.UPPER,
                    WordCase.UPPER,
                    "_",
                    false
            );

    /**
     * {@code fooBar → Foo_Bar}
     */
    public static final CaseConverter CAMEL_SNAKE_CASE =
            new CaseConverter(
                    WordCase.CAPITALIZE,
                    WordCase.CAPITALIZE,
                    "_",
                    false
            );

    /**
     * {@code fooBar → Foo-Bar} (with special HTTP abbreviation handling)
     */
    public static final CaseConverter HTTP_HEADER_CASE =
            new CaseConverter(
                    WordCase.CAPITALIZE,
                    WordCase.CAPITALIZE,
                    "-",
                    true
            );

    /**
     * Converts the input string using this converter's case rules and the
     * default generic word splitter (same boundary rules as camel-snake-kebab).
     *
     * @param input the string to convert (never null)
     * @return the converted string
     */
    public String convert(String input) {
        return computeGeneric(input);
    }

    /**
     * Converts using a custom character separator instead of generic word splitting.
     * Matches the {@code :separator} option in camel-snake-kebab.
     */
    public String convert(String input, char separator) {
        return convertSplitBy(input, splitByChar(input, separator));
    }

    /**
     * Converts using a custom string separator.
     */
    public String convert(String input, String separator) {
        return convertSplitBy(input, splitByString(input, separator));
    }

    /**
     * Converts using a custom regex separator.
     */
    public String convert(String input, Pattern separator) {
        return convertSplitBy(input, separator.split(input, -1));
    }

    /**
     * The main conversion algorithm. Walks the input char array once,
     * detecting word boundaries and writing transformed characters directly
     * into a StringBuilder.
     *
     * <p>Word boundary rules (identical to camel-snake-kebab's generic-split):
     * <ul>
     *   <li>Whitespace characters (-, _, space, tab, newline, etc.) are boundaries; the whitespace is skipped.</li>
     *   <li>Non-upper followed by upper: boundary before the upper char ({@code fooBar → foo|Bar})</li>
     *   <li>Non-number followed by number: boundary before the number ({@code foo3 → foo|3})</li>
     *   <li>Upper-upper-lower sequence: boundary before the last upper ({@code IPAddress → IP|Address})</li>
     * </ul>
     */
    private String computeGeneric(String input) {
        int len = input.length();
        if (len == 0) return "";

        byte[] classifications = new byte[len];
        for (int i = 0; i < len; i++) {
            classifications[i] = classifyChar(input.charAt(i));
        }

        boolean allWhitespace = true;
        for (int i = 0; i < len; i++) {
            if (classifications[i] != WHITESPACE) {
                allWhitespace = false;
                break;
            }
        }
        if (allWhitespace) return "";

        // Pre-size the StringBuilder. Most conversions produce output of similar
        // length to input, plus separators. +8 is a heuristic guess.
        StringBuilder sb = new StringBuilder(len + 8);

        int wordStart = -1;   // start index of current word (-1 = not yet in a word)
        boolean isFirstWord = true;

        for (int i = 0; i <= len; i++) {
            byte currentClassification = (i < len) ? classifications[i] : WHITESPACE; // sentinel at end

            if (currentClassification == WHITESPACE) {
                if (wordStart >= 0) {
                    emitWord(sb, input, wordStart, i, isFirstWord);
                    isFirstWord = false;
                    wordStart = -1;
                }
                continue;
            }

            if (wordStart < 0) {
                wordStart = i;
                continue;
            }

            byte previousClassification = classifications[i - 1];

            if (isNumberOrCaseBoundaryTransition(previousClassification, currentClassification)) {
                emitWord(sb, input, wordStart, i, isFirstWord);
                isFirstWord = false;
                wordStart = i;
                continue;
            }

            if (isEndOfAcronym(previousClassification, currentClassification, classifications, i, len)) {
                emitWord(sb, input, wordStart, i, isFirstWord);
                isFirstWord = false;
                wordStart = i;
            }
        }

        if (sb.isEmpty()) return "";

        return sb.toString();
    }

    /**
     * Changing either from:
     * - not a number to a number
     * - not an uppercase to an uppercase
     */
    private static boolean isNumberOrCaseBoundaryTransition(byte prev, byte characterClass) {
        return (prev != NUMBER && characterClass == NUMBER) || (prev != UPPER && characterClass == UPPER);
    }

    /**
     * Boundary: upper-upper-lower (e.g., IPAddress → IP|Address)
     */
    private static boolean isEndOfAcronym(byte prev, byte curr, byte[] classes, int i, int len) {
        if (prev == UPPER && curr == UPPER) {
            byte next = (i + 1 < len) ? classes[i + 1] : WHITESPACE;
            return next == LOWER;
        } else {
            return false;
        }
    }

    /**
     * Emits a word from input[start..end) into the StringBuilder,
     * applying the appropriate case transformation and prepending separator
     * if this is not the first word.
     */
    private void emitWord(StringBuilder sb, String input, int start, int end, boolean isFirstWord) {
        if (start >= end) return;

        if (!isFirstWord) {
            sb.append(separator);
        }

        var wordCase = isFirstWord ? firstWordCase : restWordCase;

        // HTTP Header Case: check if the uppercased word is in the special set
        if (isHttpHeaderCase) {
            String upper = upperSubstring(input, start, end);
            if (HTTP_UPPER_WORDS.contains(upper)) {
                sb.append(upper);
                return;
            }
        }

        switch (wordCase) {
            case LOWER:
                for (int i = start; i < end; i++) sb.append(toLower(input.charAt(i)));
                break;
            case UPPER:
                for (int i = start; i < end; i++) sb.append(toUpper(input.charAt(i)));
                break;
            case CAPITALIZE:
                sb.append(toUpper(input.charAt(start)));
                for (int i = start + 1; i < end; i++) sb.append(toLower(input.charAt(i)));
                break;
        }
    }

    /**
     * Converts using pre-split words. Applies the standard WordCase
     * transformations (no arbitrary functions).
     */
    private String convertSplitBy(String input, String[] words) {
        int count = 0;
        for (String w : words) {
            if (!w.isEmpty()) count++;
        }
        if (count == 0) return "";

        var sb = new StringBuilder(input.length() + separator.length() * count);
        var isFirstWord = true;

        for (String word : words) {
            if (word.isEmpty()) continue;

            if (!isFirstWord) sb.append(separator);

            var wordCase = isFirstWord ? firstWordCase : restWordCase;

            if (isHttpHeaderCase) {
                var upper = word.toUpperCase();
                if (HTTP_UPPER_WORDS.contains(upper)) {
                    sb.append(upper);
                    isFirstWord = false;
                    continue;
                }
            }

            switch (wordCase) {
                case LOWER:
                    sb.append(word.toLowerCase());
                    break;
                case UPPER:
                    sb.append(word.toUpperCase());
                    break;
                case CAPITALIZE:
                    sb.append(toUpper(word.charAt(0)));
                    sb.append(word.substring(1).toLowerCase());
                    break;
            }
            isFirstWord = false;
        }

        return sb.toString();
    }

    /**
     * Splits a string by a character separator. Mimics the behavior of
     * clojure.string/split for a single-char pattern.
     * <p>
     * Takes a two-pass approach: count segments first to allocate an exact-sized array,
     * avoiding both the regex overhead of String.split() and the resizing cost
     * of an intermediate ArrayList.
     */
    private static String[] splitByChar(String input, char sep) {
        if (input.isEmpty()) return new String[]{""};

        int segmentsCount = 1;
        for (int i = 0; i < input.length(); i++) {
            if (input.charAt(i) == sep) segmentsCount++;
        }

        String[] parts = new String[segmentsCount];
        int idx = 0;
        int start = 0;
        for (int i = 0; i < input.length(); i++) {
            if (input.charAt(i) == sep) {
                parts[idx++] = input.substring(start, i);
                start = i + 1;
            }
        }
        parts[idx] = input.substring(start);

        int lastNonEmpty = parts.length - 1;
        while (lastNonEmpty > 0 && parts[lastNonEmpty].isEmpty()) lastNonEmpty--;
        if (lastNonEmpty < parts.length - 1) {
            String[] trimmed = new String[lastNonEmpty + 1];
            System.arraycopy(parts, 0, trimmed, 0, trimmed.length);
            return trimmed;
        }
        return parts;
    }

    /**
     * Splits a string by a string separator. Uses Pattern.quote for safety,
     * matching the original camel-snake-kebab behavior.
     */
    private static String[] splitByString(String input, String sep) {
        if (input.isEmpty()) return new String[]{""};
        return Pattern.compile(Pattern.quote(sep)).split(input, -1);
    }

    private static char toLower(char c) {
        return (c >= 'A' && c <= 'Z') ? (char) (c | 0x20) : c;
    }

    private static char toUpper(char c) {
        return (c >= 'a' && c <= 'z') ? (char) (c & ~0x20) : c;
    }

    /**
     * Returns the uppercased substring input[start..end) without going through
     * substring + toUpperCase (which would create 2 intermediate strings).
     */
    private static String upperSubstring(String input, int start, int end) {
        var buf = new char[end - start];
        for (int i = start; i < end; i++) {
            buf[i - start] = toUpper(input.charAt(i));
        }
        return new String(buf);
    }
}
