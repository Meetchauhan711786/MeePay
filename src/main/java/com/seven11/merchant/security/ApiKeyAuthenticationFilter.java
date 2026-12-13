package com.seven11.merchant.security;

import com.seven11.common.exceptions.RateLimitException;
import com.seven11.common.ratelimit.RateLimitResult;
import com.seven11.common.ratelimit.RateLimiter;
import com.seven11.merchant.cache.ApiKeyCache;
import com.seven11.merchant.cache.ApiKeyCacheEntry;
import com.seven11.merchant.entities.ApiKey;
import com.seven11.merchant.repository.ApiKeyRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class ApiKeyAuthenticationFilter extends OncePerRequestFilter {

    private final ApiKeyRepository apiKeyRepository;
    private final PasswordEncoder passwordEncoder;
    private final HandlerExceptionResolver handlerExceptionResolver;
    private final MerchantContext merchantContext;
    private final ApiKeyCache apiKeyCache;
    private final RateLimiter rateLimiter;

    public static final String BASIC_PREFIX = "Basic ";

    @Value("${app.rate-limit.use-case.api-key.request-per-minute:60}")
    private Integer requestPerMinute;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        log.info("Incoming request: {}", request.getRequestURI());

        try {
            String header = request.getHeader("Authorization");
            if (header == null || !header.startsWith(BASIC_PREFIX)) {
                filterChain.doFilter(request, response);
                return;
            }

            String[] credentials = decode(header);
            if (credentials == null) {
                throw new BadCredentialsException("Malformed API key header");
            }

            String keyId = credentials[0];
            String rawSecret = credentials[1];

            ApiKeyCacheEntry apiKeyEntry = apiKeyCache.get(keyId)
                    .orElseGet(() -> loadAndCache(keyId));

            if (apiKeyEntry == null || apiKeyEntry.notFound()) {
                throw new BadCredentialsException("Invalid or missing API Key");
            }

            RateLimitResult rateLimitResult = rateLimiter.check("apikey:" + keyId, requestPerMinute, 60);
            if (!rateLimitResult.isAllowed()) {
                log.warn("Too many requests keyId={}", keyId);
                throw new RateLimitException("Too many requests", rateLimitResult.retryAfterSeconds());
            }

            response.setHeader("X-RateLimit-Limit", String.valueOf(requestPerMinute));
            response.setHeader("X-RateLimit-Remaining", String.valueOf(rateLimitResult.remaining()));

            if (!apiKeyEntry.enabled() || !secretMatches(rawSecret, apiKeyEntry)) {
                throw new BadCredentialsException("Invalid or missing API Key");
            }

            var auth = new UsernamePasswordAuthenticationToken(
                    keyId, null, List.of(new SimpleGrantedAuthority("API_KEY_ROLE"))
            );
            SecurityContextHolder.getContext().setAuthentication(auth);

            merchantContext.setMerchantId(apiKeyEntry.merchantId());
            merchantContext.setKeyId(apiKeyEntry.keyId());

            filterChain.doFilter(request, response);
        } catch (Exception e) {
            handlerExceptionResolver.resolveException(request, response, null, e);
        }
    }

    private ApiKeyCacheEntry loadAndCache(String keyId) {
        ApiKey apiKey = apiKeyRepository.findByKeyId(keyId).orElse(null);

        if (apiKey == null) {
            ApiKeyCacheEntry negativeEntry = ApiKeyCacheEntry.builder()
                    .keyId(keyId)
                    .notFound(true)
                    .build();
            apiKeyCache.put(keyId, negativeEntry, Duration.ofSeconds(60));
            return negativeEntry;
        }

        ApiKeyCacheEntry apiKeyCacheEntry = ApiKeyCacheEntry.builder()
                .keyId(apiKey.getKeyId())
                .keySecretHash(apiKey.getKeySecretHash())
                .previousKeySecretHash(apiKey.getPreviousKeySecretHash())
                .gracePeriodExpiresAt(apiKey.getGracePeriodExpiresAt())
                .merchantId(apiKey.getMerchant().getId())
                .environment(apiKey.getEnvironment())
                .enabled(apiKey.isEnabled())
                .notFound(false)
                .build();
        apiKeyCache.put(keyId, apiKeyCacheEntry);
        return apiKeyCacheEntry;
    }

    private boolean secretMatches(String rawSecret, ApiKeyCacheEntry apiKey) {
        if (passwordEncoder.matches(rawSecret, apiKey.keySecretHash())) {
            return true;
        }
        return apiKey.isInGracePeriod()
                && apiKey.previousKeySecretHash() != null
                && passwordEncoder.matches(rawSecret, apiKey.previousKeySecretHash());
    }

    private String[] decode(String header) {
        try {
            String encoded = header.substring(BASIC_PREFIX.length()).trim();
            String decoded = new String(Base64.getDecoder().decode(encoded), StandardCharsets.UTF_8);
            int colon = decoded.indexOf(':');
            if (colon < 1) {
                return null;
            }
            return new String[]{decoded.substring(0, colon), decoded.substring(colon + 1)};
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
