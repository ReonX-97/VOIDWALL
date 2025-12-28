# Spring Cloud Gateway Service

The reactive API gateway component of the AI-Powered Security Gateway system. Built on Spring Cloud Gateway for high-performance, non-blocking request routing with integrated AI security filtering.

## 📋 Overview

This service acts as the main entry point for all API requests, providing:
- Dynamic request routing
- AI-powered security filtering
- IP blacklist management
- Real-time threat blocking
- Management dashboard

## 🗂️ Architecture

```
┌──────────────────────────────────────────────────┐
│              Spring Cloud Gateway                │
│                                                  │
│  ┌────────────────────────────────────────────┐  │
│  │  AiSecurityFilter (Order: -100)            │  │
│  │  ├─ Extract Client IP                      │  │
│  │  ├─ Check Redis Blacklist                  │  │
│  │  ├─ Analyze Request (gRPC → AI Service)    │  │
│  │  └─ Block/Forward Decision                 │  │
│  └────────────────────────────────────────────┘  │
│                                                  │
│  ┌──────────────────┐  ┌──────────────────────┐  │
│  │ RouteController  │  │ BlacklistController  │  │
│  └──────────────────┘  └──────────────────────┘  │
│                                                  │
│  ┌────────────────────────────────────────────┐  │
│  │ RedisRouteDefinitionRepository             │  │
│  │ (Loads dynamic routes from Redis)          │  │
│  └────────────────────────────────────────────┘  │
└──────────────────────────────────────────────────┘
```

## 📁 Project Structure

```
gateway/
├── src/main/
│   ├── java/com/secure/gateway/
│   │   ├── config/                    # Configuration classes
│   │   │   ├── JacksonConfig.java           # JSON serialization
│   │   │   ├── RedisConfig.java             # Redis connection
│   │   │   └── RedisRouteDefinitionRepository.java  # Dynamic routes
│   │   │
│   │   ├── controller/                # REST API controllers
│   │   │   ├── RouteController.java         # Route management
│   │   │   ├── BlacklistController.java     # IP blacklist
│   │   │   └── DashboardController.java     # UI controller
│   │   │
│   │   ├── service/                   # Business logic
│   │   │   └── AiSecurityFilter.java        # Security filter
│   │   │
│   │   ├── model/                     # Data models
│   │   │   └── RouteEntity.java             # Route model
│   │   │
│   │   └── GatewayApplication.java    # Main application
│   │
│   ├── proto/                         # gRPC definitions
│   │   └── security.proto
│   │
│   └── resources/
│       ├── application.yaml           # Configuration
│       ├── static/                    # Frontend assets
│       │   ├── css/dashboard.css
│       │   └── js/dashboard.js
│       └── templates/
│           └── dashboard.html
│
├── pom.xml                            # Maven dependencies
└── README.md                          # This file
```

## 🚀 Getting Started

### Prerequisites

- **Java 21+** (JDK)
- **Maven 3.6+**
- **Redis** (running on configured host/port)
- **AI Service** (Python service on port 50051)

### Installation

#### 1. Configure Redis

Edit `src/main/resources/application.yaml`:

```yaml
spring:
  data:
    redis:
      host: your-redis-host.com
      port: 18210
      password: your-redis-password
      ssl:
        enabled: false  # Set true for Redis Cloud
      timeout: 10000ms
      connect-timeout: 15000ms
```

#### 2. Configure gRPC Connection

```yaml
grpc:
  client:
    security-service:
      address: static://localhost:50051
      negotiationType: PLAINTEXT
```

#### 3. Build and Run

```bash
# Clean build
./mvnw clean install

# Run application
./mvnw spring-boot:run

# Or build JAR and run
./mvnw clean package
java -jar target/ai-security-gateway-1.0.0.jar
```

The gateway will start on **http://localhost:8080**

## 🔧 Configuration

### Application Properties

Key configuration sections in `application.yaml`:

#### Server Configuration
```yaml
server:
  port: 8080
```

#### Static Routes
```yaml
spring:
  cloud:
    gateway:
      routes:
        # Example: API route
        - id: my-api
          uri: http://localhost:8081
          predicates:
            - Path=/api/**
          order: 10
```

#### Security Settings
```yaml
security:
  blacklist:
    key-prefix: "blacklist:ip:"
    ttl: 3600  # seconds
```

#### CORS Configuration
```yaml
spring:
  cloud:
    gateway:
      globalcors:
        cors-configurations:
          '[/**]':
            allowedOrigins: "*"
            allowedMethods: [GET, POST, PUT, DELETE, OPTIONS]
```

### Environment Variables

You can override configuration using environment variables:

```bash
export REDIS_HOST=your-redis-host.com
export REDIS_PORT=18210
export REDIS_PASSWORD=your-password
export GRPC_HOST=localhost
export GRPC_PORT=50051
```

## 📖 API Documentation

### Route Management API

#### List All Routes
```bash
GET /java/api/routes
```

Response:
```json
[
  {
    "id": "python-api",
    "uri": "http://localhost:8081",
    "predicates": ["Path=/api/**"],
    "filters": ["StripPrefix=1"],
    "order": 10,
    "enabled": true
  }
]
```

#### Get Specific Route
```bash
GET /java/api/routes/{id}
```

#### Create Route
```bash
POST /java/api/routes
Content-Type: application/json

{
  "id": "new-service",
  "uri": "http://localhost:9000",
  "predicates": ["Path=/new/**"],
  "filters": ["StripPrefix=1"],
  "order": 20,
  "enabled": true
}
```

#### Update Route
```bash
PUT /java/api/routes/{id}
Content-Type: application/json

{
  "id": "new-service",
  "uri": "http://localhost:9001",
  "predicates": ["Path=/new/**"],
  "filters": ["StripPrefix=1"],
  "order": 20,
  "enabled": true
}
```

#### Delete Route
```bash
DELETE /java/api/routes/{id}
```

#### Toggle Route Status
```bash
PATCH /java/api/routes/{id}/toggle
```

#### Route Statistics
```bash
GET /java/api/routes/stats
```

Response:
```json
{
  "totalRoutes": 5,
  "enabledRoutes": 4,
  "disabledRoutes": 1
}
```

### IP Blacklist API

#### List Blacklisted IPs
```bash
GET /java/api/blacklist
```

Response:
```json
[
  {
    "ip": "192.168.1.100",
    "ttl": 3200,
    "expiresIn": "53m 20s"
  }
]
```

#### Check Specific IP
```bash
GET /java/api/blacklist/{ip}
```

#### Add IP to Blacklist
```bash
POST /java/api/blacklist
Content-Type: application/json

{
  "ip": "192.168.1.100",
  "ttl": "7200"  # optional, defaults to config value
}
```

#### Remove IP from Blacklist
```bash
DELETE /java/api/blacklist/{ip}
```

#### Clear All Blacklist
```bash
DELETE /java/api/blacklist
```

#### Blacklist Statistics
```bash
GET /java/api/blacklist/stats
```

Response:
```json
{
  "totalBlacklisted": 15,
  "defaultTtl": 3600
}
```

### Dashboard

#### Access Dashboard
```bash
GET /dashboard
```

Serves the interactive management dashboard UI.

## 🔌 Key Components

### AiSecurityFilter

The main security filter that:
1. Extracts client IP from headers
2. Checks Redis blacklist
3. Reads and caches request body
4. Calls AI service via gRPC for analysis
5. Blocks malicious requests
6. Forwards safe requests to downstream services

```java
@Component
public class AiSecurityFilter implements GlobalFilter, Ordered {
    
    @Override
    public Mono<Void> filter(ServerWebExchange exchange, 
                             GatewayFilterChain chain) {
        // Security logic here
    }
    
    @Override
    public int getOrder() {
        return -100;  // High priority
    }
}
```

### RedisRouteDefinitionRepository

Loads route configurations from Redis dynamically:

```java
@Component
public class RedisRouteDefinitionRepository 
    implements RouteDefinitionRepository {
    
    @Override
    public Flux<RouteDefinition> getRouteDefinitions() {
        // Load routes from Redis
    }
}
```

### Controllers

- **RouteController**: Manages dynamic routes
- **BlacklistController**: Manages IP blacklist
- **DashboardController**: Serves the UI

## 🧪 Testing

### Unit Tests

```bash
./mvnw test
```

### Integration Tests

```bash
./mvnw verify
```

### Manual Testing

#### Test Normal Request
```bash
curl -X GET http://localhost:8080/test-api/test \
  -H "Content-Type: application/json"
```

#### Test SQL Injection (Should Block)
```bash
curl -X POST http://localhost:8080/test-api/test \
  -H "Content-Type: application/json" \
  -d '{"query": "SELECT * FROM users WHERE id=1 OR 1=1"}'
```

Expected response:
```json
{
  "error": "Access Denied",
  "message": "Request blocked: SQL Injection Detector Detected"
}
```

#### Test Route Management
```bash
# Create route
curl -X POST http://localhost:8080/java/api/routes \
  -H "Content-Type: application/json" \
  -d '{
    "id": "test-route",
    "uri": "http://httpbin.org",
    "predicates": ["Path=/test/**"],
    "filters": ["StripPrefix=1"],
    "enabled": true
  }'

# Test route
curl http://localhost:8080/test-api/get

# Delete route
curl -X DELETE http://localhost:8080/java/api/routes/test-route
```

## 🛠️ Development

### Building

```bash
# Clean build
./mvnw clean install

# Skip tests
./mvnw clean install -DskipTests

# Build without running
./mvnw clean package
```

### Running in Development Mode

```bash
# With hot reload
./mvnw spring-boot:run

# With debug enabled
./mvnw spring-boot:run -Dspring-boot.run.jvmArguments="-Xdebug -Xrunjdwp:transport=dt_socket,server=y,suspend=n,address=5005"
```

### Generating gRPC Code

After modifying `src/main/proto/security.proto`:

```bash
./mvnw clean compile
```

The generated files will be in:
- `target/generated-sources/protobuf/java/`
- `target/generated-sources/protobuf/grpc-java/`

### Adding Custom Filters

Create a new filter class:

```java
@Component
public class CustomFilter implements GlobalFilter, Ordered {
    
    @Override
    public Mono<Void> filter(ServerWebExchange exchange, 
                             GatewayFilterChain chain) {
        // Your custom logic
        return chain.filter(exchange);
    }
    
    @Override
    public int getOrder() {
        return 0;  // Set priority
    }
}
```

## 🐛 Troubleshooting

### Gateway Won't Start

**Issue**: Port 8080 already in use
```bash
# Find process using port 8080
lsof -i :8080

# Kill process
kill -9 <PID>
```

**Issue**: Cannot connect to Redis
```bash
# Test Redis connection
redis-cli -h your-host -p 18210 -a password ping

# Check configuration
cat src/main/resources/application.yaml | grep redis
```

### gRPC Connection Failed

**Issue**: AI service not responding
```bash
# Check if AI service is running
lsof -i :50051

# Test gRPC endpoint
grpcurl -plaintext localhost:50051 list

# Check logs
tail -f logs/spring.log
```

### Routes Not Loading

**Issue**: Routes not appearing from Redis
```bash
# Check Redis keys
redis-cli -h host -p port -a password
> KEYS gateway:route:*

# Verify route format
> GET gateway:route:python-api
```

**Solution**: Ensure route JSON is valid and properly formatted.

### Performance Issues

**Issue**: High latency
- Check Redis connection latency
- Verify AI service response times
- Monitor gRPC call duration
- Review filter order and logic

**Enable detailed logging**:
```yaml
logging:
  level:
    com.secure.gateway: DEBUG
    org.springframework.cloud.gateway: DEBUG
```

## 📊 Monitoring

### Health Checks

```bash
# Application health
curl http://localhost:8080/actuator/health

# Detailed health
curl http://localhost:8080/actuator/health/readiness
```

### Metrics

```bash
# All metrics
curl http://localhost:8080/actuator/metrics

# Specific metric
curl http://localhost:8080/actuator/metrics/http.server.requests
```

### Logging

Configure logging in `application.yaml`:

```yaml
logging:
  level:
    root: INFO
    com.secure.gateway: DEBUG
  pattern:
    console: "%d{yyyy-MM-dd HH:mm:ss} - %msg%n"
  file:
    name: logs/gateway.log
```

## 🔒 Security Considerations

1. **API Keys**: Implement API key authentication
2. **Rate Limiting**: Add rate limiting filters
3. **HTTPS**: Use HTTPS in production
4. **Redis Security**: Enable Redis authentication and SSL
5. **Input Validation**: Validate all inputs
6. **CORS**: Configure CORS appropriately for production

## 📈 Performance Tuning

### JVM Options

```bash
java -Xms512m -Xmx2g \
     -XX:+UseG1GC \
     -jar target/ai-security-gateway-1.0.0.jar
```

### Connection Pool

```yaml
spring:
  data:
    redis:
      lettuce:
        pool:
          max-active: 20
          max-idle: 10
          min-idle: 5
```

### WebFlux Configuration

```yaml
spring:
  webflux:
    base-path: /
```

## 🤝 Contributing

See main [README.md](../README.md#contributing) for contribution guidelines.

---

**Part of the AI-Powered API Security Gateway Project**

[← Back to Main Documentation](../README.md)