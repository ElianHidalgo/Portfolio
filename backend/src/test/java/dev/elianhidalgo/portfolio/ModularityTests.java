package dev.elianhidalgo.portfolio;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

class ModularityTests {

    private static final Path DOCS_DIR = Path.of("target", "spring-modulith-docs");

    @Test
    void moduleBoundariesAreRespected() {
        ApplicationModules.of(PortfolioApplication.class).verify();
    }

    @Test
    void writesModuleDocumentation() {
        new Documenter(ApplicationModules.of(PortfolioApplication.class)).writeDocumentation();

        assertThat(DOCS_DIR.resolve("components.puml")).isRegularFile();
        for (String module : List.of("auth", "contact", "profile", "projects", "publishing", "shared")) {
            assertThat(DOCS_DIR.resolve("module-" + module + ".puml")).isRegularFile();
            assertThat(DOCS_DIR.resolve("module-" + module + ".adoc")).isRegularFile();
        }
    }
}
