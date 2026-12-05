package com.bharathinternships;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class BharathInternshipsApplication {

    public static void main(String[] args) {
        validateDatabaseEnvironment();
        SpringApplication.run(BharathInternshipsApplication.class, args);
    }

    private static void validateDatabaseEnvironment() {
        String password = System.getenv("DB_PASSWORD");
        if (password == null || password.isBlank()) {
            throw new IllegalStateException("Set the required database environment variable: DB_PASSWORD");
        }

        String databaseUrl = System.getenv("DB_URL");
        if (databaseUrl != null && !databaseUrl.startsWith("jdbc:postgresql:")) {
            throw new IllegalStateException("DB_URL must be a PostgreSQL JDBC URL.");
        }
    }
}
