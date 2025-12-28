#!/bin/bash

# Color codes for output
GREEN='\033[0;32m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

echo -e "${BLUE}Setting up environment variables...${NC}"

# Export environment variables
export REDIS_HOST=redis-18210.c321.us-east-1-2.ec2.cloud.redislabs.com
export REDIS_PORT=18210
export REDIS_PASSWORD=JPPcx1cf6Sy8dYV2I2jMROBvWYJL3CPO

export GRPC_PORT=50051
export FLASK_REST_PORT=8081
export SPRING_REST_PORT=8080

echo -e "${GREEN}✓ Environment variables exported${NC}"

# Create .env file for Python backend
echo -e "${BLUE}Creating .env file for Python backend...${NC}"

cat > backbone_AI/.env << EOF
# Redis Configuration
REDIS_HOST=${REDIS_HOST}
REDIS_PORT=${REDIS_PORT}
REDIS_PASSWORD=${REDIS_PASSWORD}
REDIS_SSL=False

# Server Configuration
GRPC_PORT=${GRPC_PORT}
REST_PORT=${FLASK_REST_PORT}
GRPC_MAX_WORKERS=10

# Model Configuration
MODEL_KEY_PREFIX=security:model:
MODEL_LIST_KEY=security:models
MAX_MALICIOUS_REQUESTS=100
EOF

echo -e "${GREEN}✓ .env file created successfully${NC}"

# Create application.yaml for Java Gateway
echo -e "${BLUE}Creating application.yaml for Java Gateway...${NC}"

cat > gateway/src/main/resources/application.yaml << EOF
server:
  port: ${SPRING_REST_PORT}

spring:
  application:
    name: ai-security-gateway

  # --- Redis Cloud Configuration ---
  data:
    redis:
      host: ${REDIS_HOST}
      port: ${REDIS_PORT}
      password: ${REDIS_PASSWORD}
      ssl:
        enabled: false
      timeout: 10000ms
      connect-timeout: 15000ms
      lettuce:
        pool:
          max-active: 10
          max-idle: 8
          min-idle: 2
          max-wait: 5000ms
        shutdown-timeout: 2000ms

  # --- Static Resources ---
  webflux:
    static-path-pattern: /**
    base-path: /
  web:
    resources:
      static-locations: classpath:/static/
      cache:
        period: 0

  # --- Gateway Configuration ---
  cloud:
    gateway:
      # Static routes (always loaded from YAML)
      routes:
        # Java APIs
        - id: java-api
          uri: http://localhost:${SPRING_REST_PORT}
          predicates:
            - Path=/java/**
          filters:
            - StripPrefix=1
          order: 0

        # Python APIs
        - id: python-api
          uri: http://localhost:${FLASK_REST_PORT}
          predicates:
            - Path=/python/**
          filters:
            - StripPrefix=1
          order: 0

        # Actuator APIs
        - id: actuator-api
          uri: http://localhost:${SPRING_REST_PORT}
          predicates:
            - Path=/actuator/**
          filters:
            - StripPrefix=0
          order: 0

      globalcors:
        cors-configurations:
          '[/**]':
            allowedOrigins: "*"
            allowedMethods:
              - GET
              - POST
              - DELETE
              - PUT
              - OPTIONS
            allowedHeaders: "*"
            maxAge: 3600

# --- gRPC Configuration ---
grpc:
  client:
    security-service:
      address: static://localhost:${GRPC_PORT}
      negotiationType: PLAINTEXT
      enableKeepAlive: true
      keepAliveTime: 300s
      keepAliveTimeout: 25s
      enable-keep-alive: true
      keep-alive-without-calls: true

# --- Security Configuration ---
security:
  blacklist:
    key-prefix: "blacklist:ip:"
    ttl: 900

# --- Logging & Management ---
management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics
  endpoint:
    health:
      show-details: always

# logging:
  # level:
    # com.secure.gateway: DEBUG
    # org.springframework.cloud.gateway: DEBUG
    # io.grpc: DEBUG
    # io.lettuce.core: DEBUG
    # sorg.springframework.data.redis: DEBUG
EOF

echo -e "${GREEN}✓ application.yaml created successfully${NC}"
echo ""
echo "Environment setup complete!"
echo "You can now run your application."