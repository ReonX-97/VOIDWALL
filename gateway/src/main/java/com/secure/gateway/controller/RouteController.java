package com.secure.gateway.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.secure.gateway.model.RouteEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.event.RefreshRoutesEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * REST API Controller for Dynamic Route Management
 * Provides endpoints to view, add, update, and delete gateway routes
 */
@RestController
@RequestMapping("/api/routes")
@CrossOrigin(origins = "*", maxAge = 3600)
public class RouteController {

    private static final Logger log = LoggerFactory.getLogger(RouteController.class);
    private static final String ROUTE_KEY_PREFIX = "gateway:route:";

    private final ReactiveStringRedisTemplate redisTemplate;
    private final ApplicationEventPublisher eventPublisher;
    private final ObjectMapper objectMapper;

    public RouteController(
            ReactiveStringRedisTemplate redisTemplate,
            ApplicationEventPublisher eventPublisher,
            ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.eventPublisher = eventPublisher;
        this.objectMapper = objectMapper;
    }

    /**
     * Get all routes
     */
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public Flux<RouteEntity> getAllRoutes() {
        log.info("Fetching all routes");

        String pattern = ROUTE_KEY_PREFIX + "*";

        return redisTemplate.keys(pattern)
                .flatMap(key -> redisTemplate.opsForValue().get(key)
                        .map(json -> {
                            try {
                                return objectMapper.readValue(json, RouteEntity.class);
                            } catch (Exception e) {
                                log.error("Error parsing route: {}", key, e);
                                return null;
                            }
                        })
                        .filter(Objects::nonNull))
                .doOnError(e -> log.error("Error fetching routes", e));
    }

    /**
     * Get specific route by ID
     */
    @GetMapping("/{id}")
    public Mono<ResponseEntity<RouteEntity>> getRoute(@PathVariable String id) {
        log.info("Fetching route: {}", id);

        String key = ROUTE_KEY_PREFIX + id;

        return redisTemplate.opsForValue().get(key)
                .map(json -> {
                    try {
                        RouteEntity route = objectMapper.readValue(json, RouteEntity.class);
                        return ResponseEntity.ok(route);
                    } catch (Exception e) {
                        log.error("Error parsing route: {}", id, e);
                        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).<RouteEntity>build();
                    }
                })
                .defaultIfEmpty(ResponseEntity.notFound().build())
                .doOnError(e -> log.error("Error fetching route {}", id, e));
    }

    /**
     * Create new route
     */
    @PostMapping
    public Mono<ResponseEntity<Map<String, Object>>> createRoute(@RequestBody RouteEntity route) {

        if (route.getId() == null || route.getId().trim().isEmpty()) {
            Map<String, Object> error = new HashMap<>();
            error.put("error", "Route ID is required");
            return Mono.just(ResponseEntity.badRequest().body(error));
        }

        if (route.getUri() == null || route.getUri().trim().isEmpty()) {
            Map<String, Object> error = new HashMap<>();
            error.put("error", "Route URI is required");
            return Mono.just(ResponseEntity.badRequest().body(error));
        }

        log.info("Creating route: {}", route.getId());

        String key = ROUTE_KEY_PREFIX + route.getId();

        return redisTemplate.hasKey(key)
                .flatMap(exists -> {
                    if (exists) {
                        Map<String, Object> error = new HashMap<>();
                        error.put("error", "Route with ID " + route.getId() + " already exists");
                        return Mono.just(ResponseEntity.status(HttpStatus.CONFLICT).body(error));
                    }

                    try {
                        String json = objectMapper.writeValueAsString(route);
                        return redisTemplate.opsForValue().set(key, json)
                                .then(Mono.fromRunnable(() -> {
                                    eventPublisher.publishEvent(new RefreshRoutesEvent(this));
                                    log.info("Route {} created and gateway refreshed", route.getId());
                                }))
                                .then(Mono.fromCallable(() -> {
                                    Map<String, Object> response = new HashMap<>();
                                    response.put("message", "Route created successfully");
                                    response.put("id", route.getId());
                                    return ResponseEntity.status(HttpStatus.CREATED).body(response);
                                }));
                    } catch (Exception e) {
                        log.error("Error creating route: {}", route.getId(), e);
                        Map<String, Object> error = new HashMap<>();
                        error.put("error", "Failed to create route: " + e.getMessage());
                        return Mono.just(ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error));
                    }
                })
                .doOnError(e -> log.error("Error creating route {}", route.getId(), e));
    }

    /**
     * Update existing route
     */
    @PutMapping("/{id}")
    public Mono<ResponseEntity<Map<String, Object>>> updateRoute(
            @PathVariable String id,
            @RequestBody RouteEntity route) {

        log.info("Updating route: {}", id);

        route.setId(id); // Ensure ID matches path parameter

        String key = ROUTE_KEY_PREFIX + id;

        return redisTemplate.hasKey(key)
                .flatMap(exists -> {
                    if (!exists) {
                        Map<String, Object> error = new HashMap<>();
                        error.put("error", "Route not found");
                        return Mono.just(ResponseEntity.notFound().<Map<String, Object>>build());
                    }

                    try {
                        String json = objectMapper.writeValueAsString(route);
                        return redisTemplate.opsForValue().set(key, json)
                                .then(Mono.fromRunnable(() -> {
                                    eventPublisher.publishEvent(new RefreshRoutesEvent(this));
                                    log.info("Route {} updated and gateway refreshed", id);
                                }))
                                .then(Mono.fromCallable(() -> {
                                    Map<String, Object> response = new HashMap<>();
                                    response.put("message", "Route updated successfully");
                                    response.put("id", id);
                                    return ResponseEntity.ok(response);
                                }));
                    } catch (Exception e) {
                        log.error("Error updating route: {}", id, e);
                        Map<String, Object> error = new HashMap<>();
                        error.put("error", "Failed to update route: " + e.getMessage());
                        return Mono.just(ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error));
                    }
                })
                .doOnError(e -> log.error("Error updating route {}", id, e));
    }

    /**
     * Delete route
     */
    @DeleteMapping("/{id}")
    public Mono<ResponseEntity<Map<String, Object>>> deleteRoute(@PathVariable String id) {
        log.info("Deleting route: {}", id);

        String key = ROUTE_KEY_PREFIX + id;

        return redisTemplate.delete(key)
                .map(deleted -> {
                    Map<String, Object> response = new HashMap<>();

                    if (deleted > 0) {
                        eventPublisher.publishEvent(new RefreshRoutesEvent(this));
                        response.put("message", "Route deleted successfully");
                        log.info("Route {} deleted and gateway refreshed", id);
                        return ResponseEntity.ok(response);
                    } else {
                        response.put("error", "Route not found");
                        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
                    }
                })
                .doOnError(e -> log.error("Error deleting route {}", id, e));
    }

    /**
     * Toggle route enabled/disabled
     */
    @PatchMapping("/{id}/toggle")
    public Mono<ResponseEntity<Map<String, Object>>> toggleRoute(@PathVariable String id) {
        log.info("Toggling route: {}", id);

        String key = ROUTE_KEY_PREFIX + id;

        return redisTemplate.opsForValue().get(key)
                .flatMap(json -> {
                    try {
                        RouteEntity route = objectMapper.readValue(json, RouteEntity.class);
                        route.setEnabled(!route.isEnabled());

                        String updatedJson = objectMapper.writeValueAsString(route);
                        return redisTemplate.opsForValue().set(key, updatedJson)
                                .then(Mono.fromRunnable(() -> {
                                    eventPublisher.publishEvent(new RefreshRoutesEvent(this));
                                    log.info("Route {} toggled to {} and gateway refreshed",
                                            id, route.isEnabled());
                                }))
                                .then(Mono.fromCallable(() -> {
                                    Map<String, Object> response = new HashMap<>();
                                    response.put("message", "Route toggled successfully");
                                    response.put("id", id);
                                    response.put("enabled", route.isEnabled());
                                    return ResponseEntity.ok(response);
                                }));
                    } catch (Exception e) {
                        log.error("Error toggling route: {}", id, e);
                        Map<String, Object> error = new HashMap<>();
                        error.put("error", "Failed to toggle route: " + e.getMessage());
                        return Mono.just(ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error));
                    }
                })
                .switchIfEmpty(Mono.fromCallable(() -> {
                    Map<String, Object> error = new HashMap<>();
                    error.put("error", "Route not found");
                    return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error);
                }))
                .doOnError(e -> log.error("Error toggling route {}", id, e));
    }

    /**
     * Get route statistics
     */
    @GetMapping("/stats")
    public Mono<ResponseEntity<Map<String, Object>>> getStats() {
        log.info("Fetching route statistics");

        String pattern = ROUTE_KEY_PREFIX + "*";

        return redisTemplate.keys(pattern)
                .flatMap(key -> redisTemplate.opsForValue().get(key)
                        .map(json -> {
                            try {
                                return objectMapper.readValue(json, RouteEntity.class);
                            } catch (Exception e) {
                                return null;
                            }
                        })
                        .filter(Objects::nonNull))
                .collectList()
                .map(routes -> {
                    long enabledCount = routes.stream().filter(Objects::nonNull).filter(RouteEntity::isEnabled).count();
                    long disabledCount = routes.size() - enabledCount;

                    Map<String, Object> stats = new HashMap<>();
                    stats.put("totalRoutes", routes.size());
                    stats.put("enabledRoutes", enabledCount);
                    stats.put("disabledRoutes", disabledCount);

                    return ResponseEntity.ok(stats);
                })
                .doOnError(e -> log.error("Error fetching stats", e));
    }
}