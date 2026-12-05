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
    void convertsNeonPostgresSchemeWithoutRetainingEmbeddedCredentials() {
        String databaseUrl = "postgres://neon-user:neon-secret@ep-example-pooler.us-east-2.aws.neon.tech/app?sslmode=require";

        assertThat(BharathInternshipsApplication.toJdbcUrl(databaseUrl))
                .isEqualTo("jdbc:postgresql://ep-example-pooler.us-east-2.aws.neon.tech/app?sslmode=require")
                .doesNotContain("neon-secret");
    }

    @Test
    void enforcesSslForVercelUrlsAndPreservesOtherQueryParameters() {
        String databaseUrl = "postgres://neon-user:secret@db.example.com:5432/app?sslmode=disable&channel_binding=require";

        assertThat(BharathInternshipsApplication.toVercelJdbcUrl(databaseUrl))
                .isEqualTo("jdbc:postgresql://db.example.com:5432/app?channel_binding=require&sslmode=require")
                .doesNotContain("secret");
    }

    @Test
    void addsSslModeToVercelJdbcUrlsWhenItIsMissing() {
        assertThat(BharathInternshipsApplication.toVercelJdbcUrl(
                "jdbc:postgresql://db.example.com:5432/app"))
                .isEqualTo("jdbc:postgresql://db.example.com:5432/app?sslmode=require");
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
    void acceptsNeonPoolerAndDirectUrlsForTheSameDatabase() {
        String pooledUrl =
                "postgres://user:secret@ep-project-pooler.us-east-2.aws.neon.tech:5432/neondb?sslmode=require";
        String directUrl =
                "postgres://user:secret@ep-project.us-east-2.aws.neon.tech:5432/neondb?sslmode=require";

        org.assertj.core.api.Assertions.assertThatCode(() ->
                        BharathInternshipsApplication.validateSameVercelDatabase(pooledUrl, directUrl))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsPooledAndDirectUrlsThatPointToDifferentDatabases() {
        String pooledUrl = "postgres://user:secret@ep-project-pooler.us-east-2.aws.neon.tech/neondb";
        String directUrl = "postgres://user:secret@ep-other.us-east-2.aws.neon.tech/otherdb";

        assertThatThrownBy(() ->
                        BharathInternshipsApplication.validateSameVercelDatabase(pooledUrl, directUrl))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("DB_POSTGRES_URL and DB_POSTGRES_URL_NON_POOLING must target the same Neon database.")
                .hasMessageNotContaining("secret");
    }

    @Test
    void acceptsRemotePostgresqlDatabaseUrlsForVercel() {
        org.assertj.core.api.Assertions.assertThatCode(() ->
                        BharathInternshipsApplication.validateVercelDatabaseUrl(
                                "postgresql://user:password@db.example.com:5432/internships"))
                .doesNotThrowAnyException();
    }
}
