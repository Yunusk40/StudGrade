package at.studgrade.judge.judging;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Normalized comparison: ignores \r\n vs. \n, trailing spaces of each line and empty lines at the end. */
public final class OutputComparator {

    private OutputComparator() {
    }

    public static boolean matches(String expected, String actual) {
        return normalize(expected).equals(normalize(actual));
    }

    static List<String> normalize(String text) {
        List<String> lines = new ArrayList<>(Arrays.stream(text.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1))
                .map(String::stripTrailing)
                .toList());
        while (!lines.isEmpty() && lines.getLast().isEmpty()) {
            lines.removeLast();
        }
        return lines;
    }
}
