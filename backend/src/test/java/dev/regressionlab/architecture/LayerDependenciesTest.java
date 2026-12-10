package dev.regressionlab.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

class LayerDependenciesTest {
    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("dev.regressionlab");

    @Test
    void domainOnlyDependsOnJavaAndItself() {
        noClasses().that().resideInAPackage("..domain..").should().dependOnClassesThat()
                .resideOutsideOfPackages("..domain..", "java..").check(CLASSES);
    }

    @Test
    void applicationOnlyDependsOnJavaAndInnerLayers() {
        noClasses().that().resideInAPackage("..application..").should().dependOnClassesThat()
                .resideOutsideOfPackages("..application..", "..domain..", "java..").check(CLASSES);
    }

    @Test
    void httpGoesThroughUseCases() {
        noClasses().that().resideInAPackage("..infra.api..").should().dependOnClassesThat()
                .resideInAnyPackage("..infra.repository..", "..domain.repository..", "..config..").check(CLASSES);
    }
}
