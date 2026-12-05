package com.ifsc.prosigaa.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.oauth2.client.web.AuthorizationRequestRepository;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Collection;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Armazena o estado temporário do fluxo OAuth2 em um cookie HttpOnly assinado com HMAC,
 * permitindo que a API permaneça 100% stateless (SessionCreationPolicy.STATELESS).
 */
public class HttpCookieOAuth2AuthorizationRequestRepository
        implements AuthorizationRequestRepository<OAuth2AuthorizationRequest> {

    public static final String COOKIE_NAME = "prosigaa_oauth2_auth_request";
    private static final long COOKIE_TTL_SECONDS = 180L;

    private final SecretKey signingKey;

    public HttpCookieOAuth2AuthorizationRequestRepository(String secret) {
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public OAuth2AuthorizationRequest loadAuthorizationRequest(HttpServletRequest request) {
        String cookieValue = readCookie(request);
        if (cookieValue == null || cookieValue.isBlank()) {
            return null;
        }
        return deserialize(cookieValue);
    }

    @Override
    public void saveAuthorizationRequest(OAuth2AuthorizationRequest authorizationRequest,
                                         HttpServletRequest request,
                                         HttpServletResponse response) {
        if (authorizationRequest == null) {
            clearCookie(request, response);
            return;
        }

        String signedPayload = serialize(authorizationRequest);
        ResponseCookie cookie = ResponseCookie.from(COOKIE_NAME, signedPayload)
                .httpOnly(true)
                .secure(request.isSecure())
                .path("/")
                .sameSite("Lax")
                .maxAge(COOKIE_TTL_SECONDS)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    @Override
    public OAuth2AuthorizationRequest removeAuthorizationRequest(HttpServletRequest request,
                                                                 HttpServletResponse response) {
        OAuth2AuthorizationRequest authorizationRequest = loadAuthorizationRequest(request);
        clearCookie(request, response);
        return authorizationRequest;
    }

    private void clearCookie(HttpServletRequest request, HttpServletResponse response) {
        ResponseCookie cookie = ResponseCookie.from(COOKIE_NAME, "")
                .httpOnly(true)
                .secure(request.isSecure())
                .path("/")
                .sameSite("Lax")
                .maxAge(0)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private String readCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (COOKIE_NAME.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private String serialize(OAuth2AuthorizationRequest request) {
        Instant now = Instant.now();
        return Jwts.builder()
                .claim("authorizationUri", request.getAuthorizationUri())
                .claim("clientId", request.getClientId())
                .claim("redirectUri", request.getRedirectUri())
                .claim("scopes", request.getScopes())
                .claim("state", request.getState())
                .claim("additionalParameters", request.getAdditionalParameters())
                .claim("attributes", request.getAttributes())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(COOKIE_TTL_SECONDS)))
                .signWith(signingKey)
                .compact();
    }

    @SuppressWarnings("unchecked")
    private OAuth2AuthorizationRequest deserialize(String signedPayload) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(signedPayload)
                    .getPayload();

            String authorizationUri = claims.get("authorizationUri", String.class);
            String clientId = claims.get("clientId", String.class);
            String redirectUri = claims.get("redirectUri", String.class);
            String state = claims.get("state", String.class);
            if (authorizationUri == null || clientId == null || state == null) {
                return null;
            }

            Set<String> scopes = new LinkedHashSet<>();
            Object rawScopes = claims.get("scopes");
            if (rawScopes instanceof Collection<?> collection) {
                for (Object item : collection) {
                    if (item != null) {
                        scopes.add(item.toString());
                    }
                }
            }

            Map<String, Object> additionalParameters = new LinkedHashMap<>();
            Object rawParams = claims.get("additionalParameters");
            if (rawParams instanceof Map<?, ?> map) {
                map.forEach((k, v) -> {
                    if (k != null && v != null) {
                        additionalParameters.put(k.toString(), v);
                    }
                });
            }

            Map<String, Object> attributes = new LinkedHashMap<>();
            Object rawAttrs = claims.get("attributes");
            if (rawAttrs instanceof Map<?, ?> map) {
                map.forEach((k, v) -> {
                    if (k != null && v != null) {
                        attributes.put(k.toString(), v);
                    }
                });
            }

            return OAuth2AuthorizationRequest.authorizationCode()
                    .authorizationUri(authorizationUri)
                    .clientId(clientId)
                    .redirectUri(redirectUri)
                    .scopes(scopes)
                    .state(state)
                    .additionalParameters(additionalParameters)
                    .attributes(attrs -> attrs.putAll(attributes))
                    .build();
        } catch (JwtException | IllegalArgumentException exception) {
            return null;
        }
    }
}
