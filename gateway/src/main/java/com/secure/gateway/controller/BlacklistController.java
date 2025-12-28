package com.secure.gateway.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * REST API Controller for IP Blacklist Management
 * Provides endpoints to view, add, and remove blacklisted IPs
 */
@RestController
@RequestMapping("/api/blacklist")
@CrossOrigin(origins = "*", maxAge = 3600)
public class BlacklistController {

    private static final Logger log = LoggerFactory.getLogger(BlacklistController.class);

    private final ReactiveStringRedisTemplate redisTemplate;
    private final String blacklistKeyPrefix;
    private final Duration blacklistTtl;

    public BlacklistController(
            ReactiveStringRedisTemplate redisTemplate,
            @Value("${security.blacklist.key-prefix:blacklist:ip:}") String blacklistKeyPrefix,
            @Value("${security.blacklist.ttl:3600}") long blacklistTtlSeconds) {
        this.redisTemplate = redisTemplate;
        this.blacklistKeyPrefix = blacklistKeyPrefix;
        this.blacklistTtl = Duration.ofSeconds(blacklistTtlSeconds);
    }

    /**
     * Get all blacklisted IPs with their TTL
     */
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public Flux<Map<String, Object>> getAllBlacklistedIps() {
        log.info("Fetching all blacklisted IPs");

        String pattern = blacklistKeyPrefix + "*";

        return redisTemplate.keys(pattern)
                .flatMap(key -> {
                    String ip = key.replace(blacklistKeyPrefix, "");

                    return redisTemplate.getExpire(key)
                            .map(ttl -> {
                                Map<String, Object> ipInfo = new HashMap<>();
                                ipInfo.put("ip", ip);
                                ipInfo.put("ttl", ttl.getSeconds());
                                ipInfo.put("expiresIn", formatDuration(ttl));
                                return ipInfo;
                            });
                })
                .doOnError(e -> log.error("Error fetching blacklisted IPs", e));
    }

    /**
     * Check if specific IP is blacklisted
     */
    @GetMapping("/{ip}")
    public Mono<ResponseEntity<Map<String, Object>>> checkIp(@PathVariable String ip) {
        log.info("Checking if IP is blacklisted: {}", ip);

        String key = blacklistKeyPrefix + ip;

        return redisTemplate.hasKey(key)
                .flatMap(exists -> {
                    if (exists)
                        return redisTemplate.getExpire(key)
                                .map(ttl -> {
                                    Map<String, Object> response = new HashMap<>();
                                    response.put("ip", ip);
                                    response.put("blacklisted", true);
                                    response.put("ttl", ttl.getSeconds());
                                    response.put("expiresIn", formatDuration(ttl));
                                    return ResponseEntity.ok(response);
                                });
                    else {
                        Map<String, Object> response = new HashMap<>();
                        response.put("ip", ip);
                        response.put("blacklisted", false);
                        return Mono.just(ResponseEntity.ok(response));
                    }
                })
                .doOnError(e -> log.error("Error checking IP {}", ip, e));
    }

    /**
     * Add IP to blacklist
     */
    @PostMapping
    public Mono<ResponseEntity<Map<String, Object>>> addToBlacklist(
            @RequestBody Map<String, String> request) {

        String ip = request.get("ip");
        String customTtlStr = request.get("ttl");

        if (ip == null || ip.trim().isEmpty()) {
            Map<String, Object> error = new HashMap<>();
            error.put("error", "IP address is required");
            return Mono.just(ResponseEntity.badRequest().body(error));
        }

        // Validate IP format
        if (!isValidIp(ip)) {
            Map<String, Object> error = new HashMap<>();
            error.put("error", "Invalid IP address format");
            return Mono.just(ResponseEntity.badRequest().body(error));
        }

        log.info("Adding IP to blacklist: {}", ip);

        Duration ttl = blacklistTtl;
        if (customTtlStr != null && !customTtlStr.isEmpty())
            try {
                ttl = Duration.ofSeconds(Long.parseLong(customTtlStr));
            } catch (NumberFormatException e) {
                log.warn("Invalid TTL provided, using default: {}", customTtlStr);
            }

        String key = blacklistKeyPrefix + ip;
        Duration finalTtl = ttl;

        return redisTemplate.opsForValue()
                .set(key, "1", finalTtl)
                .map(success -> {
                    Map<String, Object> response = new HashMap<>();
                    response.put("ip", ip);
                    response.put("message", "IP added to blacklist");
                    response.put("ttl", finalTtl.getSeconds());
                    response.put("expiresIn", formatDuration(finalTtl));
                    log.info("Successfully blacklisted IP: {}", ip);
                    return ResponseEntity.status(HttpStatus.CREATED).body(response);
                })
                .doOnError(e -> log.error("Error adding IP to blacklist: {}", ip, e));
    }

    /**
     * Remove IP from blacklist
     */
    @DeleteMapping("/{ip}")
    public Mono<ResponseEntity<Map<String, Object>>> removeFromBlacklist(@PathVariable String ip) {
        log.info("Removing IP from blacklist: {}", ip);

        String key = blacklistKeyPrefix + ip;

        return redisTemplate.delete(key)
                .map(deleted -> {
                    Map<String, Object> response = new HashMap<>();
                    response.put("ip", ip);

                    if (deleted > 0) {
                        response.put("message", "IP removed from blacklist");
                        log.info("Successfully removed IP from blacklist: {}", ip);
                        return ResponseEntity.ok(response);
                    } else {
                        response.put("message", "IP was not in blacklist");
                        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
                    }
                })
                .doOnError(e -> log.error("Error removing IP from blacklist: {}", ip, e));
    }

    /**
     * Clear all blacklisted IPs
     */
    @DeleteMapping
    public Mono<ResponseEntity<Map<String, Object>>> clearAllBlacklist() {
        log.warn("Clearing all blacklisted IPs");

        String pattern = blacklistKeyPrefix + "*";

        return redisTemplate.keys(pattern)
                .flatMap(redisTemplate::delete)
                .reduce(0L, Long::sum)
                .map(count -> {
                    Map<String, Object> response = new HashMap<>();
                    response.put("message", "Blacklist cleared");
                    response.put("removedCount", count);
                    log.info("Cleared {} IPs from blacklist", count);
                    return ResponseEntity.ok(response);
                })
                .doOnError(e -> log.error("Error clearing blacklist", e));
    }

    /**
     * Get blacklist statistics
     */
    @GetMapping("/stats")
    public Mono<ResponseEntity<Map<String, Object>>> getStats() {
        log.info("Fetching blacklist statistics");

        String pattern = blacklistKeyPrefix + "*";

        return redisTemplate.keys(pattern)
                .count()
                .map(count -> {
                    Map<String, Object> stats = new HashMap<>();
                    stats.put("totalBlacklisted", count);
                    stats.put("defaultTtl", blacklistTtl.getSeconds());
                    return ResponseEntity.ok(stats);
                })
                .doOnError(e -> log.error("Error fetching stats", e));
    }

    /**
     * Validate IP address format
     */
    private boolean isValidIp(String ip) {
        if (ip == null || ip.isEmpty())
            return false;

        // Basic IPv4 validation
        String ipv4Pattern = "^((25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\\.){3}(25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)$";

        // Basic IPv6 validation (simplified)
        String ipv6Pattern = "^([0-9a-fA-F]{1,4}:){7}[0-9a-fA-F]{1,4}$";

        return ip.matches(ipv4Pattern) || ip.matches(ipv6Pattern);
    }

    /**
     * Format duration in human-readable format
     */
    private String formatDuration(Duration duration) {
        long seconds = duration.getSeconds();

        if (seconds < 60) return seconds + "s";
        else if (seconds < 3600) return (seconds / 60) + "m " + (seconds % 60) + "s";
        else {
            long hours = seconds / 3600;
            long minutes = (seconds % 3600) / 60;
            return hours + "h " + minutes + "m";
        }
    }
}