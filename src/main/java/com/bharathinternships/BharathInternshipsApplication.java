package com.bharathinternships;

import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class BharathInternshipsApplication {

    public static void main(String[] args) {
        boolean vercelProfileActive = isVercelProfileActive(args);
        String databaseUrl = vercelProfileActive
                ? requiredEnvironmentVariable("DB_POSTGRES_URL", "DB_URL")
                : requiredEnvironmentVariable("DB_URL");
        String databaseUsername = vercelProfileActive
                ? requiredEnvironmentVariable("DB_POSTGRES_USER", "DB_USERNAME")
                : requiredEnvironmentVariable("DB_USERNAME");
        String databasePassword = vercelProfileActive
                ? requiredEnvironmentVariable("DB_POSTGRES_PASSWORD", "DB_PASSWORD")
                : requiredEnvironmentVariable("DB_PASSWORD");
        if (vercelProfileActive) {
            validateVercelDatabaseUrl(databaseUrl);
            String nonPoolingUrl = optionalEnvironmentVariable("DB_POSTGRES_URL_NON_POOLING");
            if (nonPoolingUrl != null) {
                validateVercelDatabaseUrl(nonPoolingUrl);
                System.setProperty("spring.flyway.url", toVercelJdbcUrl(nonPoolingUrl));
                System.setProperty("spring.flyway.user", databaseUsername);
                System.setProperty("spring.flyway.password", databasePassword);
            }
        }
        System.setProperty(
                "spring.datasource.url",
                vercelProfileActive ? toVercelJdbcUrl(databaseUrl) : toJdbcUrl(databaseUrl));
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
        String value = optionalEnvironmentVariable(name);
        if (value == null) {
            throw new IllegalStateException("Set the required database environment variable: " + name);
        }
        return value;
    }

    private static String requiredEnvironmentVariable(String preferredName, String fallbackName) {
        String value = optionalEnvironmentVariable(preferredName);
        if (value != null) {
            return value;
        }
        value = optionalEnvironmentVariable(fallbackName);
        if (value == null) {
            throw new IllegalStateException(
                    "Set one of the required database environment variables: "
                            + preferredName + " or " + fallbackName);
        }
        return value;
    }

    private static String optionalEnvironmentVariable(String name) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? null : value.trim();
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

    static String toVercelJdbcUrl(String databaseUrl) {
        String jdbcUrl = toJdbcUrl(databaseUrl);
        int queryStart = jdbcUrl.indexOf('?');
        String baseUrl = queryStart < 0 ? jdbcUrl : jdbcUrl.substring(0, queryStart);
        List<String> queryParameters = new ArrayList<>();

        if (queryStart >= 0 && queryStart + 1 < jdbcUrl.length()) {
            String[] existingParameters = jdbcUrl.substring(queryStart + 1).split("&");
            for (String parameter : existingParameters) {
                int valueSeparator = parameter.indexOf('=');
                String name = valueSeparator < 0 ? parameter : parameter.substring(0, valueSeparator);
                if (!name.equalsIgnoreCase("sslmode")) {
                    queryParameters.add(parameter);
                }
            }
        }

        queryParameters.add("sslmode=require");
        return baseUrl + "?" + String.join("&", queryParameters);
    }
}
