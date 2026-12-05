package com.bharathinternships;

import java.net.URI;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class BharathInternshipsApplication {

    public static void main(String[] args) {
        String databaseUrl = requiredEnvironmentVariable("DB_URL");
        requiredEnvironmentVariable("DB_USERNAME");
        requiredEnvironmentVariable("DB_PASSWORD");
        System.setProperty("spring.datasource.url", toJdbcUrl(databaseUrl));
        SpringApplication.run(BharathInternshipsApplication.class, args);
    }

    private static String requiredEnvironmentVariable(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Set the required database environment variable: " + name);
        }
        return value.trim();
    }

    static String toJdbcUrl(String databaseUrl) {
        if (databaseUrl.startsWith("jdbc:postgresql://")) {
            return databaseUrl;
        }

        try {
            URI uri = URI.create(databaseUrl);
            if (!("postgres".equalsIgnoreCase(uri.getScheme())
                    || "postgresql".equalsIgnoreCase(uri.getScheme()))
                    || uri.getHost() == null
                    || uri.getRawPath() == null
                    || uri.getRawPath().length() < 2
                    || uri.getRawFragment() != null) {
                throw new IllegalArgumentException();
            }

            String authority = uri.getRawAuthority();
            int userInfoEnd = authority.lastIndexOf('@');
            if (userInfoEnd >= 0) {
                authority = authority.substring(userInfoEnd + 1);
            }
            String query = uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery();
            return "jdbc:postgresql://" + authority + uri.getRawPath() + query;
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("DB_URL must be a PostgreSQL JDBC or PostgreSQL connection URL.");
        }
    }
}
