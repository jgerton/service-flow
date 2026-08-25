package com.jon.serviceflow.common.config;

import static org.assertj.core.api.Assertions.assertThat;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class TimeConfigurationTest {

    private final TimeConfiguration configuration = new TimeConfiguration();

    @Test
    void applicationClockUsesUtc() {
        Clock clock = configuration.clock();

        assertThat(clock.getZone()).isEqualTo(ZoneOffset.UTC);
    }

    @Test
    void jacksonUsesIsoStringsAndPreservesInputOffset() throws Exception {
        JsonMapper.Builder builder = JsonMapper.builder().findAndAddModules();
        configuration.utcJacksonCustomizer().customize(builder);
        ObjectMapper objectMapper = builder.build();
        OffsetDateTime timestamp = OffsetDateTime.parse("2026-09-02T09:00:00-08:00");

        assertThat(objectMapper.writeValueAsString(timestamp))
                .isEqualTo("\"2026-09-02T09:00:00-08:00\"");
        OffsetDateTime parsed = objectMapper.readValue(
                "\"2026-09-02T09:00:00-08:00\"", OffsetDateTime.class);
        assertThat(parsed).isEqualTo(timestamp);
        assertThat(parsed.getOffset()).isEqualTo(ZoneOffset.ofHours(-8));
    }
}
