package com.secure.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.r2dbc.R2dbcAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;

/**
 * Main application class for AI-Powered API Security Gateway.
 * This gateway provides intelligent threat detection by:
 * - Intercepting all incoming requests
 * - Checking IP blacklists in Redis
 * - Analyzing request patterns using AI via gRPC
 * - Blocking malicious traffic and blacklisting bad actors
 * - Forwarding safe requests to downstream services
 **/
@SpringBootApplication(exclude = {
		R2dbcAutoConfiguration.class,
		DataSourceAutoConfiguration.class
})
public class GatewayApplication {
	public static void main(String[] args) {
		SpringApplication.run(GatewayApplication.class, args);
	}
}