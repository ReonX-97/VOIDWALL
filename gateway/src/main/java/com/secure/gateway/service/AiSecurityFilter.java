package com.secure.gateway.service;

import com.secure.gateway.grpc.RequestPayload;
import com.secure.gateway.grpc.RiskAssessment;
import com.secure.gateway.grpc.RiskLevel;
import com.secure.gateway.grpc.SecurityServiceGrpc.SecurityServiceBlockingStub;

import io.grpc.StatusRuntimeException;
import net.devh.boot.grpc.client.inject.GrpcClient;
import jakarta.annotation.PostConstruct;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.filter.factory.rewrite.CachedBodyOutputMessage;
import org.springframework.cloud.gateway.support.BodyInserterContext;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;

import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ReactiveHttpOutputMessage;
import org.springframework.http.codec.HttpMessageReader;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpRequestDecorator;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.BodyInserter;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.server.HandlerStrategies;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.server.ServerWebExchange;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

/**
 * Global Security Filter for AI-Powered API Security
 * Flow:
 * 1. Extract client IP address
 * 2. Check Redis blacklist
 * 3. Read and cache request body
 * 4. Call gRPC AI service for risk assessment
 * 5. Block malicious requests and blacklist IPs
 * 6. Forward safe requests downstream
 */
@Component
public class AiSecurityFilter implements GlobalFilter, Ordered {
    private static final Logger log = LoggerFactory.getLogger(AiSecurityFilter.class);
    private final List<HttpMessageReader<?>> messageReaders;
    private final ReactiveStringRedisTemplate redisTemplate;
    private final String blacklistKeyPrefix;
    private final Duration blacklistTtl;

    @GrpcClient("security-service")
    private SecurityServiceBlockingStub securityServiceStub;

    public AiSecurityFilter(
            ReactiveStringRedisTemplate redisTemplate,
            @Value("${security.blacklist.key-prefix:blacklist:ip:}") String blacklistKeyPrefix,
            @Value("${security.blacklist.ttl:3600}") long blacklistTtlSeconds) {
        this.redisTemplate = redisTemplate;
        this.blacklistKeyPrefix = blacklistKeyPrefix;
        this.blacklistTtl = Duration.ofSeconds(blacklistTtlSeconds);
        this.messageReaders = HandlerStrategies.withDefaults().messageReaders();
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String clientIp = extractClientIp(request);
        log.info("Processing request from IP: {} to URL: {}", clientIp, request.getURI());

        return isIpBlacklisted(clientIp)
                .flatMap(blacklisted -> {
                    if (blacklisted) {
                        log.warn("Blocked request from blacklisted IP: {}", clientIp);
                        return blockRequest(exchange, "IP address is blacklisted");
                    }
                    return readBodyAndAnalyze(exchange, clientIp, chain);
                });
    }

    /**
     * Read request body, analyze it, and forward the request with body intact
     */
    private Mono<Void> readBodyAndAnalyze(ServerWebExchange exchange,
                                          String clientIp,
                                          GatewayFilterChain chain) {
        ServerRequest serverRequest = ServerRequest.create(exchange, messageReaders);

        return serverRequest.bodyToMono(String.class)
                .defaultIfEmpty("")
                .flatMap(body -> analyzeRequest(exchange.getRequest(), body, clientIp)
                        .flatMap(assessment -> {
                            RiskLevel riskLevel = assessment.getRiskLevel();

                            log.info("Risk assessment for {}: {} - {}",
                                    clientIp, riskLevel, assessment.getReason());

                            if (riskLevel == RiskLevel.MALICIOUS)
                                return blacklistIp(clientIp)
                                        .then(blockRequest(exchange,
                                                "Request blocked: " + assessment.getReason()));
                            else if (riskLevel == RiskLevel.SUSPICIOUS)
                                log.warn("Suspicious request from {}: {}",
                                        clientIp, assessment.getReason());
                            return forwardWithBody(exchange, chain, body);
                        })
                        .onErrorResume(e -> {
                            log.error("Error during security analysis for {}: {}",
                                    clientIp, e.getMessage(), e);
                            return forwardWithBody(exchange, chain, body);
                        }));
    }

    /**
     * Forward the request downstream with the cached body
     */
    private Mono<Void> forwardWithBody(ServerWebExchange exchange,
                                       GatewayFilterChain chain,
                                       String cachedBody) {
        BodyInserter<String, ReactiveHttpOutputMessage> bodyInserter = BodyInserters.fromValue(cachedBody);
        HttpHeaders headers = new HttpHeaders();
        headers.putAll(exchange.getRequest().getHeaders());
        headers.remove(HttpHeaders.TRANSFER_ENCODING);
        CachedBodyOutputMessage outputMessage = new CachedBodyOutputMessage(exchange, headers);

        return bodyInserter.insert(outputMessage, new BodyInserterContext())
                .then(Mono.defer(() -> {
                    ServerHttpRequest decorator = new ServerHttpRequestDecorator(
                            exchange.getRequest()) {

                        @Override
                        public HttpHeaders getHeaders() {
                            long contentLength = headers.getContentLength();
                            HttpHeaders httpHeaders = new HttpHeaders();
                            httpHeaders.putAll(headers);

                            if (contentLength > 0) httpHeaders.setContentLength(contentLength);
                            else httpHeaders.set(HttpHeaders.TRANSFER_ENCODING, "chunked");

                            return httpHeaders;
                        }

                        @Override
                        public Flux<DataBuffer> getBody() {
                            return outputMessage.getBody();
                        }
                    };

                    return chain.filter(exchange.mutate().request(decorator).build());
                }));
    }

    /**
     * Extract client IP address from request headers or remote address
     */
    private String extractClientIp(ServerHttpRequest request) {
        String ip = request.getHeaders().getFirst("X-Forwarded-For");

        if (ip != null && !ip.isEmpty())
            return ip.split(",")[0].trim();

        ip = request.getHeaders().getFirst("X-Real-IP");
        if (ip != null && !ip.isEmpty())
            return ip;

        var remoteAddress = request.getRemoteAddress();
        return remoteAddress != null ? remoteAddress.getAddress().getHostAddress() : "unknown";
    }

    /**
     * Check if IP is in Redis blacklist
     */
    private Mono<Boolean> isIpBlacklisted(String ip) {
        String key = blacklistKeyPrefix + ip;

        return redisTemplate.hasKey(key)
                .defaultIfEmpty(false)
                .doOnError(e -> log.error("Redis error checking blacklist for {}: {}", ip, e.getMessage()))
                .onErrorReturn(false);
    }

    /**
     * Add IP to Redis blacklist with TTL
     */
    private Mono<Void> blacklistIp(String ip) {
        String key = blacklistKeyPrefix + ip;

        return redisTemplate.opsForValue()
                .set(key, "1", blacklistTtl)
                .doOnSuccess(success ->
                        log.info("IP {} added to blacklist for {} seconds", ip, blacklistTtl.getSeconds()))
                .doOnError(e -> log.error("Redis error blacklisting {}: {}", ip, e.getMessage()))
                .then();
    }

    /**
     * Analyze request using gRPC AI service (non-blocking)
     */
    private Mono<RiskAssessment> analyzeRequest(ServerHttpRequest request,
                                                String body,
                                                String clientIp) {
        return Mono.fromCallable(() -> {
                    RequestPayload payload = RequestPayload.newBuilder()
                            .setMethod(request.getMethod().name())
                            .setUrl(request.getURI().toString())
                            .setBody(body)
                            .setIpAddress(clientIp)
                            .build();
                    return securityServiceStub.analyzeRequest(payload);
                })
                .subscribeOn(Schedulers.boundedElastic())
                .onErrorResume(StatusRuntimeException.class, e -> {
                    log.error("gRPC call failed: {}", e.getStatus());

                    RiskAssessment safeFallback = RiskAssessment.newBuilder()
                            .setRiskLevel(RiskLevel.SAFE)
                            .setReason("AI service unavailable - allowing request")
                            .build();

                    return Mono.just(safeFallback);
                });
    }

    /**
     * Block request and return 403 Forbidden response
     */
    private Mono<Void> blockRequest(ServerWebExchange exchange, String reason) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.FORBIDDEN);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String jsonResponse = String.format(
                "{\"error\":\"Access Denied\",\"message\":\"%s\"}",
                reason
        );

        DataBuffer buffer = response.bufferFactory()
                .wrap(jsonResponse.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    /**
     * Set filter order to run early in the filter chain
     */
    @Override
    public int getOrder() {
        return -100;
    }

    /**
     * Test gRPC connection on startup
     */
    @PostConstruct
    public void init() {
        try {
            log.info("Testing gRPC connection...");

            RequestPayload testPayload = RequestPayload.newBuilder()
                    .setMethod("GET")
                    .setUrl("/health")
                    .setBody("")
                    .setIpAddress("127.0.0.1")
                    .build();

            RiskAssessment response = securityServiceStub.analyzeRequest(testPayload);
            log.info("gRPC connection successful: {}", response.getReason());
        }
        catch (Exception e) {
            log.error("gRPC connection test failed", e);
        }
    }
}