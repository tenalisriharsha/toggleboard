package com.toggleboard.api;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Regression test for issue #27: terraform/ecs.tf and terraform/README.md describe deploying a
 * built {@code toggleboard-api} container image, but {@code mvn package} did not produce a jar
 * that {@code java -jar} can run (spring-boot-maven-plugin was declared with no execution bound
 * to the {@code repackage} goal, so the plain, non-executable jar was left in place). That made
 * the documented AWS deployment impossible to carry out.
 */
class PackagedJarIsExecutableTest {

    @Test
    @Timeout(value = 3, unit = TimeUnit.MINUTES)
    void mvnPackageProducesAJarThatRunsWithJavaJar() throws IOException, InterruptedException {
        Path repoRoot = findRepoRoot();
        Path apiModule = repoRoot.resolve("toggleboard-api");

        // Build fresh so this reflects the current pom/source rather than a stale target/ jar
        // left over from a previous run.
        Process build = new ProcessBuilder(
                "mvn", "-q", "-B", "-pl", "toggleboard-api", "-am", "package", "-DskipTests")
                .directory(repoRoot.toFile())
                .redirectErrorStream(true)
                .start();
        String buildOutput = readAll(build.getInputStream());
        boolean buildFinished = build.waitFor(2, TimeUnit.MINUTES);
        assertThat(buildFinished).as("mvn package should finish within 2 minutes").isTrue();
        assertThat(build.exitValue())
                .as("mvn package should succeed:%n%s", buildOutput)
                .isZero();

        Path jar = findPackagedJar(apiModule.resolve("target"));

        Manifest manifest;
        try (JarFile jarFile = new JarFile(jar.toFile())) {
            manifest = jarFile.getManifest();
        }
        assertThat(manifest).as("packaged jar should have a manifest").isNotNull();
        assertThat(manifest.getMainAttributes().getValue("Main-Class"))
                .as("packaged jar's manifest should declare a Main-Class so 'java -jar' can run it")
                .isNotBlank();

        String javaBin = System.getProperty("java.home") + File.separator + "bin" + File.separator + "java";
        Process run = new ProcessBuilder(javaBin, "-jar", jar.toString(), "--server.port=0")
                .directory(apiModule.toFile())
                .redirectErrorStream(true)
                .start();
        String earlyOutput;
        try {
            earlyOutput = readFor(run, Duration.ofSeconds(8));
        } finally {
            run.destroyForcibly();
            run.waitFor(10, TimeUnit.SECONDS);
        }

        assertThat(earlyOutput)
                .as("'java -jar %s' should not fail with a missing manifest Main-Class attribute:%n%s",
                        jar, earlyOutput)
                .doesNotContain("no main manifest attribute");
    }

    private static Path findPackagedJar(Path targetDir) throws IOException {
        assertThat(Files.isDirectory(targetDir))
                .as("toggleboard-api/target should exist after 'mvn package'")
                .isTrue();
        List<Path> candidates;
        try (Stream<Path> files = Files.list(targetDir)) {
            candidates = files
                    .filter(p -> p.getFileName().toString().endsWith(".jar"))
                    .filter(p -> !p.getFileName().toString().endsWith("-sources.jar"))
                    .filter(p -> !p.getFileName().toString().endsWith("-javadoc.jar"))
                    .filter(p -> !p.getFileName().toString().endsWith(".jar.original"))
                    .collect(Collectors.toList());
        }
        assertThat(candidates)
                .as("expected exactly one packaged jar in %s, found %s", targetDir, candidates)
                .hasSize(1);
        return candidates.get(0);
    }

    private static String readAll(InputStream in) throws IOException {
        return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }

    private static String readFor(Process process, Duration duration) throws InterruptedException {
        StringBuilder sb = new StringBuilder();
        Thread reader = new Thread(() -> {
            try (InputStream in = process.getInputStream()) {
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) != -1) {
                    synchronized (sb) {
                        sb.append(new String(buf, 0, n, StandardCharsets.UTF_8));
                    }
                }
            } catch (IOException ignored) {
                // stream closes once the process is destroyed
            }
        });
        reader.setDaemon(true);
        reader.start();
        process.waitFor(duration.toMillis(), TimeUnit.MILLISECONDS);
        reader.join(Duration.ofSeconds(2).toMillis());
        synchronized (sb) {
            return sb.toString();
        }
    }

    private static Path findRepoRoot() {
        Path candidate = Path.of("").toAbsolutePath();
        for (int i = 0; i < 5; i++) {
            if (Files.isRegularFile(candidate.resolve("README.md"))
                    && Files.isDirectory(candidate.resolve("toggleboard-api"))
                    && Files.isDirectory(candidate.resolve("terraform"))) {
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
