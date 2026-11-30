package com.example.booking.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Translates Render-provided DATABASE_URL and REDIS_URL into Spring Boot properties
 * when explicit SPRING_DATASOURCE_URL / SPRING_DATA_REDIS_URL are not set.
 */
public class RenderEnvironmentPostProcessor implements EnvironmentPostProcessor {

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        Map<String, Object> overrides = new LinkedHashMap<>();

        String explicitJdbc = environment.getProperty("SPRING_DATASOURCE_URL");
        String databaseUrl = environment.getProperty("DATABASE_URL");
        if (isBlank(explicitJdbc) && !isBlank(databaseUrl)
                && (databaseUrl.startsWith("postgres://") || databaseUrl.startsWith("postgresql://"))) {
            URI uri = URI.create(databaseUrl);
            String host = uri.getHost();
            int port = uri.getPort() > 0 ? uri.getPort() : 5432;
            String path = uri.getRawPath();
            String query = uri.getRawQuery();

            StringBuilder jdbc = new StringBuilder("jdbc:postgresql://")
                    .append(host)
                    .append(':')
                    .append(port)
                    .append(path != null ? path : "");

            StringBuilder jdbcQuery = new StringBuilder();
            if (!isBlank(query)) {
                jdbcQuery.append(query);
            }
            if (host != null && host.endsWith(".render.com") && (query == null || !query.contains("sslmode="))) {
                if (jdbcQuery.length() > 0) {
                    jdbcQuery.append('&');
                }
                jdbcQuery.append("sslmode=require");
            }
            if (query == null || !query.contains("connectTimeout=")) {
                if (jdbcQuery.length() > 0) {
                    jdbcQuery.append('&');
                }
                jdbcQuery.append("connectTimeout=15");
            }
            if (query == null || !query.contains("socketTimeout=")) {
                if (jdbcQuery.length() > 0) {
                    jdbcQuery.append('&');
                }
                jdbcQuery.append("socketTimeout=30");
            }
            if (jdbcQuery.length() > 0) {
                jdbc.append('?').append(jdbcQuery);
            }
            overrides.put("spring.datasource.url", jdbc.toString());

            String userInfo = uri.getRawUserInfo();
            if (!isBlank(userInfo)) {
                String[] parts = userInfo.split(":", 2);
                overrides.put("spring.datasource.username", decode(parts[0]));
                if (parts.length > 1) {
                    overrides.put("spring.datasource.password", decode(parts[1]));
                }
            }
        }

        String explicitRedisUrl = environment.getProperty("SPRING_DATA_REDIS_URL");
        String redisUrl = environment.getProperty("REDIS_URL");
        if (isBlank(explicitRedisUrl) && !isBlank(redisUrl)) {
            overrides.put("spring.data.redis.url", redisUrl);
        }

        if (!overrides.isEmpty()) {
            environment.getPropertySources().addFirst(new MapPropertySource("renderEnv", overrides));
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private static String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }
}
