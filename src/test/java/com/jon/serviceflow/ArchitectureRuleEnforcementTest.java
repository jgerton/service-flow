package com.jon.serviceflow;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jon.architecturefixtures.TechnicianEntityFixture;
import com.jon.serviceflow.customer.api.InvalidBoundaryControllerFixture;
import com.jon.serviceflow.technician.persistence.TechnicianRepositoryFixture;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ArchitectureRuleEnforcementTest {

    private static JavaClasses invalidFixtureClasses;

    @BeforeAll
    static void importInvalidFixture() {
        invalidFixtureClasses = new ClassFileImporter().importClasses(
                InvalidBoundaryControllerFixture.class,
                TechnicianEntityFixture.class,
                TechnicianRepositoryFixture.class);
    }

    @Test
    void rejectsControllerDependencyOnAnotherModulesPersistenceLayer() {
        assertThatThrownBy(() -> ArchitectureTest.CONTROLLERS_DO_NOT_ACCESS_ANOTHER_MODULE_PERSISTENCE
                        .check(invalidFixtureClasses))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("technician persistence module");
    }

    @Test
    void rejectsJpaEntityHiddenInsideGenericControllerResponse() {
        assertThatThrownBy(() -> ArchitectureTest.CONTROLLER_METHODS_DO_NOT_EXPOSE_JPA_ENTITIES
                        .check(invalidFixtureClasses))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("TechnicianEntityFixture");
    }
}
