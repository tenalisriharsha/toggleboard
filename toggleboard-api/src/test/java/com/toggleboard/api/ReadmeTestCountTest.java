package com.toggleboard.api;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Regression test for issue #19: the README's "Testing" section states exact test
 * counts for toggleboard-api, toggleboard-client-sdk and toggleboard-console as
 * evidence of coverage. Those counts must track the actual number of tests in each
 * module, not be hand-maintained numbers that drift as tests are added.
 */
class ReadmeTestCountTest {

    private static final Pattern TEST_COUNT_LINE = Pattern.compile(
            "(\\d+) tests in `toggleboard-api` \\+ (\\d+) in `toggleboard-client-sdk` \\+ (\\d+) in\\s*"
                    + "`toggleboard-console` \\((\\d+) total\\)");

    // Built from parts so this file's own source text doesn't contain the literal
    // annotation text, which would otherwise match the pattern and inflate the count.
    private static final Pattern JAVA_TEST_ANNOTATION = Pattern.compile("@" + "Test(?!\\w)");

    private static final Pattern JS_IT_CALL = Pattern.compile(
            "\\bit(?:\\.only|\\.skip|\\.todo)?\\s*\\(");

    @Test
    void readmeTestCountsMatchTheActualNumberOfTestsInEachModule() throws IOException {
        Path repoRoot = findRepoRoot();

        String readme = Files.readString(repoRoot.resolve("README.md"));
        Matcher matcher = TEST_COUNT_LINE.matcher(readme);
        assertThat(matcher.find())
                .as("README.md should contain the 'N tests in toggleboard-api + ...' summary line")
                .isTrue();

        int documentedApiCount = Integer.parseInt(matcher.group(1));
        int documentedSdkCount = Integer.parseInt(matcher.group(2));
        int documentedConsoleCount = Integer.parseInt(matcher.group(3));
        int documentedTotal = Integer.parseInt(matcher.group(4));

        int actualApiCount = countJavaTests(repoRoot.resolve("toggleboard-api/src/test/java"));
        int actualSdkCount = countJavaTests(repoRoot.resolve("toggleboard-client-sdk/src/test/java"));
        int actualConsoleCount = countConsoleTests(repoRoot.resolve("toggleboard-console/src"));
        int actualTotal = actualApiCount + actualSdkCount + actualConsoleCount;

        assertThat(documentedApiCount)
                .as("README's toggleboard-api test count is stale (actual: %d)", actualApiCount)
                .isEqualTo(actualApiCount);
        assertThat(documentedSdkCount)
                .as("README's toggleboard-client-sdk test count is stale (actual: %d)", actualSdkCount)
                .isEqualTo(actualSdkCount);
        assertThat(documentedConsoleCount)
                .as("README's toggleboard-console test count is stale (actual: %d)", actualConsoleCount)
                .isEqualTo(actualConsoleCount);
        assertThat(documentedTotal)
                .as("README's total test count is stale (actual: %d)", actualTotal)
                .isEqualTo(actualTotal);
    }

    private static int countJavaTests(Path testSourceRoot) throws IOException {
        try (Stream<Path> files = Files.walk(testSourceRoot)) {
            return files
                    .filter(path -> path.toString().endsWith(".java"))
                    .mapToInt(ReadmeTestCountTest::countMatches)
                    .sum();
        }
    }

    private static int countMatches(Path javaFile) {
        try {
            String content = Files.readString(javaFile);
            Matcher matcher = JAVA_TEST_ANNOTATION.matcher(content);
            int count = 0;
            while (matcher.find()) {
                count++;
            }
            return count;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static int countConsoleTests(Path consoleSourceRoot) throws IOException {
        try (Stream<Path> files = Files.walk(consoleSourceRoot)) {
            return files
                    .filter(path -> path.toString().endsWith(".spec.ts"))
                    .mapToInt(ReadmeTestCountTest::countItCalls)
                    .sum();
        }
    }

    private static int countItCalls(Path specFile) {
        try {
            String content = Files.readString(specFile);
            Matcher matcher = JS_IT_CALL.matcher(content);
            int count = 0;
            while (matcher.find()) {
                count++;
            }
            return count;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Path findRepoRoot() {
        Path candidate = Path.of("").toAbsolutePath();
        for (int i = 0; i < 5; i++) {
            if (Files.isRegularFile(candidate.resolve("README.md"))
                    && Files.isDirectory(candidate.resolve("toggleboard-console"))
                    && Files.isDirectory(candidate.resolve("toggleboard-client-sdk"))) {
                return candidate;
            }
            candidate = candidate.getParent();
            if (candidate == null) {
                break;
            }
        }
        throw new IllegalStateException("Could not locate repository root from " + Path.of("").toAbsolutePath());
    }
}
