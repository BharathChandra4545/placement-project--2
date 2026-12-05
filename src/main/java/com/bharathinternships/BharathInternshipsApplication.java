package com.bharathinternships;

import java.net.URI;
import java.util.Arrays;
import java.util.Locale;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class BharathInternshipsApplication {

    public static void main(String[] args) {
        String databaseUrl = requiredEnvironmentVariable("DB_URL");
        requiredEnvironmentVariable("DB_USERNAME");
        requiredEnvironmentVariable("DB_PASSWORD");
        if (isVercelProfileActive(args)) {
            validateVercelDatabaseUrl(databaseUrl);
        }
        System.setProperty("spring.datasource.url", toJdbcUrl(databaseUrl));
        SpringApplication.run(BharathInternshipsApplication.class, args);
    }

    private static boolean isVercelProfileActive(String[] args) {
        String environmentProfiles = System.getenv("SPRING_PROFILES_ACTIVE");
        String systemProfiles = System.getProperty("spring.profiles.active", "");
        return hasVercelProfile(environmentProfiles)
                || hasVercelProfile(systemProfiles)
                || Arrays.stream(args)
                        .filter(argument -> argument.startsWith("--spring.profiles.active="))
                        .map(argument -> argument.substring(argument.indexOf('=') + 1))
                        .anyMatch(BharathInternshipsApplication::hasVercelProfile);
    }

    private static boolean hasVercelProfile(String profiles) {
        return profiles != null && Arrays.stream(profiles.split(","))
                .map(String::trim)
                .anyMatch("vercel"::equalsIgnoreCase);
    }

    static void validateVercelDatabaseUrl(String databaseUrl) {
        try {
            String uriValue = databaseUrl.startsWith("jdbc:")
                    ? databaseUrl.substring("jdbc:".length())
                    : databaseUrl;
            String host = URI.create(uriValue).getHost();
            String normalizedHost = host == null ? "" : host.toLowerCase(Locale.ROOT);
            if (isLocalDatabaseHost(normalizedHost)) {
                throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("DB_URL must point to a remote PostgreSQL database for Vercel.");
        }
    }

    private static boolean isLocalDatabaseHost(String host) {
        String unwrappedHost = host.startsWith("[") && host.endsWith("]")
                ? host.substring(1, host.length() - 1)
                : host;
        return unwrappedHost.equals("localhost")
                || unwrappedHost.endsWith(".localhost")
                || unwrappedHost.equals("127.0.0.1")
                || unwrappedHost.equals("::1")
                || unwrappedHost.equals("0.0.0.0")
                || unwrappedHost.equals("::");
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
