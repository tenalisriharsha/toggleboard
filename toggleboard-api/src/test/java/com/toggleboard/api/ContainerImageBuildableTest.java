package com.toggleboard.api;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Regression test for issue #27: terraform/ecs.tf and terraform/README.md describe deploying a
 * built {@code toggleboard-api} container image to AWS, but the repository had no Dockerfile
 * capable of producing one, and no documented command to build it. This does not require Docker
 * itself to be installed (the environment this runs in has none) -- it only checks that a
 * Dockerfile exists and plausibly builds and runs the packaged jar, and that the docs show the
 * build command.
 */
class ContainerImageBuildableTest {

    @Test
    void repositoryHasADockerfileThatBuildsAndRunsTheApiJar() throws IOException {
        Path repoRoot = findRepoRoot();

        List<Path> dockerfiles;
        try (Stream<Path> files = Files.walk(repoRoot, 2)) {
            dockerfiles = files
                    .filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().equalsIgnoreCase("Dockerfile"))
                    .collect(Collectors.toList());
        }
        assertThat(dockerfiles)
                .as("repository should contain a Dockerfile that builds a toggleboard-api image")
                .isNotEmpty();

        String dockerfile = Files.readString(dockerfiles.get(0));

        assertThat(dockerfile.toLowerCase())
                .as("Dockerfile should build the toggleboard-api module, e.g. via 'mvn package'")
                .contains("mvn")
                .contains("package");
        assertThat(dockerfile)
                .as("Dockerfile should run the packaged jar with 'java -jar' (ENTRYPOINT/CMD)")
                .containsPattern("(?s).*(ENTRYPOINT|CMD).*java.*-jar.*");
    }

    @Test
    void terraformReadmeDocumentsTheImageBuildCommand() throws IOException {
        Path repoRoot = findRepoRoot();
        String terraformReadme = Files.readString(repoRoot.resolve("terraform/README.md"));

        assertThat(terraformReadme.toLowerCase())
                .as("terraform/README.md should show the command used to build the toggleboard-api image")
                .contains("docker build");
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
