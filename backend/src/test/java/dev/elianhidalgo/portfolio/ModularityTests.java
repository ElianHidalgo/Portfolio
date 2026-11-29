package dev.elianhidalgo.portfolio;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition;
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

    @Test
    void applicationLayerDoesNotUseSpringWeb() {
        var classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("dev.elianhidalgo.portfolio");

        ArchRuleDefinition.noClasses()
                .that().resideInAPackage("..application..")
                .should().dependOnClassesThat().resideInAPackage("org.springframework.web..")
                .check(classes);
    }
}
