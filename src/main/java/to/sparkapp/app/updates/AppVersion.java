package to.sparkapp.app.updates;

import java.util.Arrays;
import java.util.regex.Pattern;

/**
 * A Spark version or release tag: numbers and an optional suffix, such as {@code 0.4.1} or
 * {@code 0.4.1-fix-installer}.
 *
 * @param numbers the numbers, without zeros at the end
 * @param suffix  the text after the numbers, or an empty string
 */
record AppVersion(int[] numbers, String suffix) {
    private static final Pattern FORMAT = Pattern.compile("v?(\\d{1,6}(?:\\.\\d{1,6})*)(?:-(.+))?");

    /** Reads a version; a development build has none and counts as older than every release. */
    static AppVersion parse(String text) {
        var match = FORMAT.matcher(text.strip());

        if (!match.matches()) {
            return new AppVersion(new int[0], "");
        }

        var numbers = Arrays.stream(match.group(1).split("\\.")).mapToInt(Integer::parseInt).toArray();
        var length = numbers.length;

        while (length > 0 && numbers[length - 1] == 0) {
            length--;
        }

        return new AppVersion(Arrays.copyOf(numbers, length), match.group(2) == null ? "" : match.group(2));
    }

    /**
     * Whether a release replaces the installed version. With the same numbers, only a release with a suffix of its
     * own does: {@code 0.4.1-fix} repairs {@code 0.4.1}, never the other way round.
     */
    boolean isNewerThan(AppVersion installed) {
        var order = Arrays.compare(numbers, installed.numbers);

        if (order != 0) {
            return order > 0;
        }

        return !suffix.isEmpty() && !suffix.equals(installed.suffix);
    }
}
