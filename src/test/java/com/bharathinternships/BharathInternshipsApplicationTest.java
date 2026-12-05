package com.bharathinternships;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class BharathInternshipsApplicationTest {

    @Test
    void acceptsPostgresqlJdbcUrl() {
        String databaseUrl = "jdbc:postgresql://db.example.com:5432/internships";

        assertThat(BharathInternshipsApplication.toJdbcUrl(databaseUrl)).isEqualTo(databaseUrl);
    }

    @Test
    void convertsRenderConnectionUrlWithoutRetainingEmbeddedCredentials() {
        String databaseUrl = "postgresql://render-user:secret-value@db.example.com:5432/internships?sslmode=require";

        assertThat(BharathInternshipsApplication.toJdbcUrl(databaseUrl))
                .isEqualTo("jdbc:postgresql://db.example.com:5432/internships?sslmode=require")
                .doesNotContain("secret-value");
    }

    @Test
    void rejectsNonPostgresqlUrlsWithoutEchoingTheInput() {
        String databaseUrl = "mysql://user:secret-value@db.example.com/internships";

        assertThatThrownBy(() -> BharathInternshipsApplication.toJdbcUrl(databaseUrl))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("DB_URL must be a PostgreSQL JDBC or PostgreSQL connection URL.")
                .hasMessageNotContaining("secret-value");
    }

    @Test
    void rejectsLoopbackDatabaseUrlsForVercel() {
        assertThatThrownBy(() -> BharathInternshipsApplication.validateVercelDatabaseUrl(
                "jdbc:postgresql://localhost:5432/internships"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("DB_URL must point to a remote PostgreSQL database for Vercel.");
        assertThatThrownBy(() -> BharathInternshipsApplication.validateVercelDatabaseUrl(
                "postgresql://user:secret-value@127.0.0.1:5432/internships"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageNotContaining("secret-value");
    }

    @Test
    void acceptsRemotePostgresqlDatabaseUrlsForVercel() {
        org.assertj.core.api.Assertions.assertThatCode(() ->
                        BharathInternshipsApplication.validateVercelDatabaseUrl(
                                "postgresql://user:password@db.example.com:5432/internships"))
                .doesNotThrowAnyException();
    }
}
