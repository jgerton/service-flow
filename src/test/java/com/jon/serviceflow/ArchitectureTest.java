package com.jon.serviceflow;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaType;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import jakarta.persistence.Entity;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.RestController;

class ArchitectureTest {

    private static final String BASE_PACKAGE = "com.jon.serviceflow";
    private static JavaClasses productionClasses;

    static final ArchRule CONTROLLERS_DO_NOT_ACCESS_ANOTHER_MODULE_PERSISTENCE = classes()
            .that()
            .areAnnotatedWith(RestController.class)
            .should(notAccessAnotherModulesPersistence())
            .allowEmptyShould(true)
            .because("feature modules communicate through application services, not another module's persistence layer");

    static final ArchRule CONTROLLER_METHODS_DO_NOT_EXPOSE_JPA_ENTITIES = classes()
            .that()
            .areAnnotatedWith(RestController.class)
            .should(notExposeJpaEntities())
            .allowEmptyShould(true)
            .because("controllers expose immutable request/response DTOs instead of persistence entities");

    @BeforeAll
    static void importProductionClasses() {
        productionClasses = new ClassFileImporter()
                .withImportOption(new ImportOption.DoNotIncludeTests())
                .importPackages(BASE_PACKAGE);
    }

    @Test
    void controllersDoNotAccessAnotherModulesPersistenceLayer() {
        CONTROLLERS_DO_NOT_ACCESS_ANOTHER_MODULE_PERSISTENCE.check(productionClasses);
    }

    @Test
    void controllerMethodsDoNotExposeJpaEntities() {
        CONTROLLER_METHODS_DO_NOT_EXPOSE_JPA_ENTITIES.check(productionClasses);
    }

    private static ArchCondition<JavaClass> notAccessAnotherModulesPersistence() {
        return new ArchCondition<>("not access another module's persistence package") {
            @Override
            public void check(JavaClass controller, ConditionEvents events) {
                Optional<String> controllerModule = moduleOf(controller.getPackageName());
                for (Dependency dependency : controller.getDirectDependenciesFromSelf()) {
                    JavaClass target = dependency.getTargetClass();
                    Optional<String> targetModule = persistenceModuleOf(target.getPackageName());
                    if (controllerModule.isPresent()
                            && targetModule.isPresent()
                            && !controllerModule.get().equals(targetModule.get())) {
                        String message = controller.getName() + " depends on " + target.getName()
                                + " in the " + targetModule.get() + " persistence module";
                        events.add(SimpleConditionEvent.violated(dependency, message));
                    }
                }
            }
        };
    }

    private static ArchCondition<JavaClass> notExposeJpaEntities() {
        return new ArchCondition<>("not expose JPA entity types in method signatures") {
            @Override
            public void check(JavaClass controller, ConditionEvents events) {
                for (JavaMethod method : controller.getMethods()) {
                    Set<JavaClass> exposedEntities = new LinkedHashSet<>();
                    collectJpaEntities(method.getReturnType(), exposedEntities);
                    method.getParameterTypes().forEach(type -> collectJpaEntities(type, exposedEntities));

                    if (!exposedEntities.isEmpty()) {
                        String entityNames = exposedEntities.stream()
                                .map(JavaClass::getName)
                                .collect(Collectors.joining(", "));
                        String message = method.getFullName() + " exposes JPA entity type(s): " + entityNames;
                        events.add(SimpleConditionEvent.violated(method, message));
                    }
                }
            }
        };
    }

    private static void collectJpaEntities(JavaType type, Set<JavaClass> result) {
        type.getAllInvolvedRawTypes().stream()
                .filter(javaClass -> javaClass.isAnnotatedWith(Entity.class))
                .forEach(result::add);
    }

    private static Optional<String> persistenceModuleOf(String packageName) {
        Optional<String> module = moduleOf(packageName);
        if (module.isEmpty()) {
            return Optional.empty();
        }
        String persistencePackage = BASE_PACKAGE + "." + module.get() + ".persistence";
        return packageName.equals(persistencePackage) || packageName.startsWith(persistencePackage + ".")
                ? module
                : Optional.empty();
    }

    private static Optional<String> moduleOf(String packageName) {
        String prefix = BASE_PACKAGE + ".";
        if (!packageName.startsWith(prefix)) {
            return Optional.empty();
        }
        String relativeName = packageName.substring(prefix.length());
        int separator = relativeName.indexOf('.');
        String module = separator < 0 ? relativeName : relativeName.substring(0, separator);
        return module.isBlank() ? Optional.empty() : Optional.of(module);
    }
}
