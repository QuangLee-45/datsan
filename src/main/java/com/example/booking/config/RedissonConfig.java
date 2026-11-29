package com.example.booking.config;

import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.redisson.config.SingleServerConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

/**
 * Configures RedissonClient from spring.data.redis.url (e.g. Render Key Value)
 * or host/port/password properties with memory-conscious pool sizing.
 */
@Configuration
public class RedissonConfig {

    @Bean(destroyMethod = "shutdown")
    public RedissonClient redissonClient(
            @Value("${spring.data.redis.url:}") String redisUrl,
            @Value("${spring.data.redis.host:localhost}") String host,
            @Value("${spring.data.redis.port:6379}") int port,
            @Value("${spring.data.redis.password:}") String password) {

        Config config = new Config();
        config.setThreads(4);
        config.setNettyThreads(4);

        SingleServerConfig server = config.useSingleServer()
                .setConnectionMinimumIdleSize(2)
                .setConnectionPoolSize(16)
                .setConnectTimeout(10000)
                .setTimeout(5000)
                .setRetryAttempts(3);

        if (redisUrl != null && !redisUrl.isBlank()) {
            URI uri = URI.create(redisUrl.trim());
            String scheme = "rediss".equalsIgnoreCase(uri.getScheme()) ? "rediss" : "redis";
            int targetPort = uri.getPort() > 0 ? uri.getPort() : 6379;
            server.setAddress(scheme + "://" + uri.getHost() + ":" + targetPort);

            String userInfo = uri.getRawUserInfo();
            if (userInfo != null && !userInfo.isBlank()) {
                String[] parts = userInfo.split(":", 2);
                if (!parts[0].isBlank()) {
                    server.setUsername(decode(parts[0]));
                }
                if (parts.length > 1 && !parts[1].isBlank()) {
                    server.setPassword(decode(parts[1]));
                }
            }

            String path = uri.getPath();
            if (path != null && path.length() > 1) {
                try {
                    server.setDatabase(Integer.parseInt(path.substring(1)));
                } catch (NumberFormatException ignored) {
                    // Use default database 0 if path is not an integer
                }
            }
        } else {
            server.setAddress("redis://" + host + ":" + port);
            if (password != null && !password.isBlank()) {
                server.setPassword(password);
            }
        }

        return Redisson.create(config);
    }

    private static String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }
}
