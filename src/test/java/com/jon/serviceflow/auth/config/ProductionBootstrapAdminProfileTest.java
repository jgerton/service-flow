package com.jon.serviceflow.auth.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class ProductionBootstrapAdminProfileTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(ProductionBootstrapAdminConfiguration.class)
            .withPropertyValues(
                    "service-flow.bootstrap-admin.email=admin@example.com",
                    "service-flow.bootstrap-admin.password=correct-horse-battery-staple");

    @Test
    void bootstrapCannotLoadOutsideProduction() {
        contextRunner
                .withPropertyValues("service-flow.bootstrap-admin.enabled=true")
                .withInitializer(context -> context.getEnvironment().setActiveProfiles("local"))
                .run(context -> {
                    assertThat(context).doesNotHaveBean(ProductionBootstrapAdminConfiguration.class);
                    assertThat(context).doesNotHaveBean(ApplicationRunner.class);
                });
    }

    @Test
    void bootstrapRequiresExplicitEnablementInProduction() {
        contextRunner
                .withPropertyValues("service-flow.bootstrap-admin.enabled=false")
                .withInitializer(context -> context.getEnvironment().setActiveProfiles("production"))
                .run(context -> {
                    assertThat(context).doesNotHaveBean(ProductionBootstrapAdminConfiguration.class);
                    assertThat(context).doesNotHaveBean(ApplicationRunner.class);
                });
    }
}
