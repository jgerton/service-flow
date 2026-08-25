package com.jon.serviceflow.auth.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class LocalDemoIdentityProfileTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(LocalDemoIdentityConfiguration.class)
            .withPropertyValues(
                    "service-flow.demo-identities.enabled=true",
                    "service-flow.demo-identities.password=test-only-password");

    @Test
    void seedConfigurationDoesNotExistInTestProfile() {
        contextRunner
                .withInitializer(context -> context.getEnvironment().setActiveProfiles("test"))
                .run(context -> {
                    assertThat(context).doesNotHaveBean(LocalDemoIdentityConfiguration.class);
                    assertThat(context).doesNotHaveBean(ApplicationRunner.class);
                });
    }

    @Test
    void seedConfigurationDoesNotExistInProductionProfile() {
        contextRunner
                .withInitializer(context -> context.getEnvironment().setActiveProfiles("production"))
                .run(context -> {
                    assertThat(context).doesNotHaveBean(LocalDemoIdentityConfiguration.class);
                    assertThat(context).doesNotHaveBean(ApplicationRunner.class);
                });
    }

    @Test
    void explicitPropertyGateDisablesSeedEvenInLocalProfile() {
        contextRunner
                .withPropertyValues("service-flow.demo-identities.enabled=false")
                .withInitializer(context -> context.getEnvironment().setActiveProfiles("local"))
                .run(context -> {
                    assertThat(context).doesNotHaveBean(LocalDemoIdentityConfiguration.class);
                    assertThat(context).doesNotHaveBean(ApplicationRunner.class);
                });
    }
}
