package com.archreview.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.mock.env.MockEnvironment;

class DatabaseUrlEnvironmentPostProcessorTest {

    @Test
    void neonStyleUrlBecomesJdbcUrlAndCredentials() {
        Map<String, Object> props = DatabaseUrlEnvironmentPostProcessor.convert(
                "postgresql://neondb_owner:p%40ss@ep-cool-1.us-west-2.aws.neon.tech/neondb?sslmode=require&channel_binding=require",
                null, null);

        assertThat(props).containsEntry("spring.datasource.url",
                "jdbc:postgresql://ep-cool-1.us-west-2.aws.neon.tech/neondb?sslmode=require&channelBinding=require");
        assertThat(props).containsEntry("spring.datasource.username", "neondb_owner");
        assertThat(props).containsEntry("spring.datasource.password", "p@ss");
    }

    @Test
    void keepsPortAndAcceptsPostgresScheme() {
        Map<String, Object> props = DatabaseUrlEnvironmentPostProcessor.convert(
                "postgres://app:secret@db.internal:6543/archreview", null, null);

        assertThat(props).containsEntry("spring.datasource.url", "jdbc:postgresql://db.internal:6543/archreview");
    }

    @Test
    void explicitCredentialsWin() {
        Map<String, Object> props = DatabaseUrlEnvironmentPostProcessor.convert(
                "postgresql://fromurl:urlpass@host/db", "explicit", "explicitpass");

        assertThat(props).containsEntry("spring.datasource.username", "explicit");
        assertThat(props).containsEntry("spring.datasource.password", "explicitpass");
    }

    @Test
    void jdbcUrlsAreLeftAlone() {
        assertThat(DatabaseUrlEnvironmentPostProcessor.convert("jdbc:postgresql://host/db", null, null)).isEmpty();
        assertThat(DatabaseUrlEnvironmentPostProcessor.convert(null, null, null)).isEmpty();
    }

    @Test
    void overridesConfiguredDatasource() {
        MockEnvironment env = new MockEnvironment()
                .withProperty("DATABASE_URL", "postgresql://u:p@host/db")
                .withProperty("spring.datasource.url", "jdbc:postgresql://localhost:5432/archreview");

        new DatabaseUrlEnvironmentPostProcessor().postProcessEnvironment(env, new SpringApplication());

        assertThat(env.getProperty("spring.datasource.url")).isEqualTo("jdbc:postgresql://host/db");
        assertThat(env.getProperty("spring.datasource.username")).isEqualTo("u");
    }
}
