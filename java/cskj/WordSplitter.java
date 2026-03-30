package cskj;

public final class WordSplitter {
    public static String[] genericSplit(String input) {
        int len = input.length();
        if (len == 0) return new String[]{""};

        byte[] classifications = new byte[len];
        boolean allWhitespace = true;
        for (int i = 0; i < len; i++) {
            classifications[i] = CaseConverter.classifyChar(input.charAt(i));
            if (classifications[i] != CaseConverter.WHITESPACE) allWhitespace = false;
        }
        if (allWhitespace) return new String[]{""};

        int wordCount = countWords(classifications, len);

        String[] result = new String[wordCount];
        int resultIdx = 0;
        int wordStart = -1;

        for (int i = 0; i <= len; i++) {
            byte currentClassification = (i < len) ? classifications[i] : CaseConverter.WHITESPACE;

            if (currentClassification == CaseConverter.WHITESPACE) {
                if (wordStart >= 0) {
                    result[resultIdx++] = input.substring(wordStart, i);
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
                result[resultIdx++] = input.substring(wordStart, i);
                wordStart = i;
                continue;
            }

            if (isEndOfAcronym(previousClassification, currentClassification, classifications, i, len)) {
                result[resultIdx++] = input.substring(wordStart, i);
                wordStart = i;
            }
        }

        if (resultIdx < result.length) {
            String[] trimmed = new String[resultIdx];
            System.arraycopy(result, 0, trimmed, 0, resultIdx);
            return trimmed;
        }

        return result;
    }

    /**
     * Counts the number of words that genericSplit would produce, without
     * allocating any substring objects. Used to pre-size the result array.
     */
    private static int countWords(byte[] classes, int len) {
        int count = 0;
        boolean inWord = false;

        for (int i = 0; i < len; i++) {
            byte currentClassification = classes[i];

            if (currentClassification == CaseConverter.WHITESPACE) {
                if (inWord) { count++; inWord = false; }
                continue;
            }

            if (!inWord) {
                inWord = true;
                continue;
            }

            byte previousClassification = classes[i - 1];

            if (isNumberOrCaseBoundaryTransition(previousClassification, currentClassification)) {
                count++;
                continue;
            }

            if (isEndOfAcronym(previousClassification, currentClassification, classes, i, len)) {
                count++;
            }
        }

        if (inWord) count++;
        return count;
    }

    private static boolean isNumberOrCaseBoundaryTransition(byte prev, byte current) {
        return (prev != CaseConverter.NUMBER && current == CaseConverter.NUMBER)
                || (prev != CaseConverter.UPPER && current == CaseConverter.UPPER);
    }

    private static boolean isEndOfAcronym(byte prev, byte curr, byte[] classes, int i, int len) {
        if (prev == CaseConverter.UPPER && curr == CaseConverter.UPPER) {
            byte next = (i + 1 < len) ? classes[i + 1] : CaseConverter.WHITESPACE;
            return next == CaseConverter.LOWER;
        }
        return false;
    }
}
