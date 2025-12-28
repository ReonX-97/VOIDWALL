package com.secure.gateway.config;

import io.lettuce.core.ClientOptions;
import io.lettuce.core.SslOptions;
import io.lettuce.core.SocketOptions;
import io.lettuce.core.protocol.ProtocolVersion;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Value;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import org.springframework.data.redis.connection.ReactiveRedisConnectionFactory;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import javax.net.ssl.SSLException;
import java.time.Duration;

/**
 * Redis Configuration for Reactive Redis Operations with SSL/TLS support
 * Supports both local Redis and Redis Cloud with SSL
 */

@Configuration
public class RedisConfig {

    private static final Logger logger = LoggerFactory.getLogger(RedisConfig.class);

    @Value("${spring.data.redis.host}")
    private String redisHost;

    @Value("${spring.data.redis.port}")
    private int redisPort;

    @Value("${spring.data.redis.password}")
    private String redisPassword;

    @Value("${spring.data.redis.ssl.enabled}")
    private boolean sslEnabled;

    @Value("${spring.data.redis.timeout}")
    private Duration timeout;

    @Value("${spring.data.redis.connect-timeout}")
    private Duration connectTimeout;

    /**
     * Configure ReactiveRedisConnectionFactory with SSL support for Redis Cloud
     */
    @Primary
    @Bean
    public ReactiveRedisConnectionFactory reactiveRedisConnectionFactory() {
        logger.info("Configuring Redis connection to {}:{} (SSL: {})",
                redisHost, redisPort, sslEnabled);

        // Redis standalone configuration
        RedisStandaloneConfiguration redisConfig = new RedisStandaloneConfiguration();
        redisConfig.setHostName(redisHost);
        redisConfig.setPort(redisPort);

        if (redisPassword != null && !redisPassword.isEmpty()) {
            redisConfig.setPassword(redisPassword);
            logger.info("Redis password configured");
        }

        // Lettuce client configuration with SSL support
        LettuceClientConfiguration.LettuceClientConfigurationBuilder clientConfigBuilder =
                LettuceClientConfiguration.builder()
                        .commandTimeout(timeout);

        // Enable SSL/TLS if configured (for Redis Cloud)
        if (sslEnabled) {
            logger.info("Enabling SSL/TLS for Redis connection");
            try {
                // Configure SSL options for Redis Cloud
                SslOptions sslOptions = SslOptions.builder()
                        .jdkSslProvider()
                        .build();

                // Configure socket options
                SocketOptions socketOptions = SocketOptions.builder()
                        .connectTimeout(connectTimeout)
                        .keepAlive(true)
                        .build();

                // Configure client options with SSL and connection settings
                ClientOptions clientOptions = ClientOptions.builder()
                        .sslOptions(sslOptions)
                        .socketOptions(socketOptions)
                        .autoReconnect(true)
                        .pingBeforeActivateConnection(true)
                        .protocolVersion(ProtocolVersion.RESP3)
                        .build();

                clientConfigBuilder
                        .clientOptions(clientOptions)
                        .useSsl();

                logger.info("SSL/TLS configuration applied successfully");
            }
            catch (Exception e) {
                logger.error("Error configuring SSL for Redis", e);
                throw new RuntimeException("Failed to configure Redis SSL", e);
            }
        }
        else {
            // Non-SSL configuration for local Redis
            SocketOptions socketOptions = SocketOptions.builder()
                    .connectTimeout(connectTimeout)
                    .keepAlive(true)
                    .build();

            ClientOptions clientOptions = ClientOptions.builder()
                    .socketOptions(socketOptions)
                    .autoReconnect(true)
                    .build();

            clientConfigBuilder.clientOptions(clientOptions);
        }

        LettuceClientConfiguration clientConfig = clientConfigBuilder.build();
        LettuceConnectionFactory factory = new LettuceConnectionFactory(redisConfig, clientConfig);

        // Initialize the factory
        factory.afterPropertiesSet();
        logger.info("Redis connection factory configured successfully");

        return factory;
    }

    /**
     * Configure ReactiveStringRedisTemplate for reactive Redis operations
     */
    @Bean
    public ReactiveStringRedisTemplate reactiveStringRedisTemplate(
            ReactiveRedisConnectionFactory connectionFactory) {

        logger.info("Configuring ReactiveStringRedisTemplate");
        StringRedisSerializer serializer = new StringRedisSerializer();
        RedisSerializationContext<String, String> serializationContext =
                RedisSerializationContext
                        .<String, String>newSerializationContext()
                        .key(serializer)
                        .value(serializer)
                        .hashKey(serializer)
                        .hashValue(serializer)
                        .build();

        return new ReactiveStringRedisTemplate(connectionFactory, serializationContext);
    }
}