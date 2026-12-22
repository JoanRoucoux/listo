package com.roucoux.listo;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

class PersistenceArchitectureTest {
    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(new ImportOption.DoNotIncludeTests())
            .importPackages("com.roucoux.listo");

    @Test
    void persistenceDoesNotDependOnTheClient() {
        noClasses()
                .that()
                .resideInAPackage("..adapter.persistence..")
                .should()
                .dependOnClassesThat()
                .resideInAPackage("..adapter.client..")
                .allowEmptyShould(true)
                .check(CLASSES);
    }

    @Test
    void clientDoesNotDependOnPersistence() {
        noClasses()
                .that()
                .resideInAPackage("..adapter.client..")
                .should()
                .dependOnClassesThat()
                .resideInAPackage("..adapter.persistence..")
                .allowEmptyShould(true)
                .check(CLASSES);
    }
}
