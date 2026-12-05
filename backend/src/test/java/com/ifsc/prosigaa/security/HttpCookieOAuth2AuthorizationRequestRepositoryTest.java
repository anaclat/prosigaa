package com.ifsc.prosigaa.security;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HttpCookieOAuth2AuthorizationRequestRepositoryTest {
    private static final String SECRET = "prosigaa-test-secret-that-is-long-enough-for-hmac-sha-256";

    @Test
    void deveSalvarCarregarERemoverRequisicaoOAuth2SemSessaoHttp() {
        var repo = new HttpCookieOAuth2AuthorizationRequestRepository(SECRET);
        OAuth2AuthorizationRequest original = OAuth2AuthorizationRequest.authorizationCode()
                .authorizationUri("https://accounts.google.com/o/oauth2/v2/auth")
                .clientId("client-id-123")
                .redirectUri("http://localhost:8080/login/oauth2/code/google")
                .scopes(Set.of("openid", "profile", "email"))
                .state("state-aleatorio-xyz")
                .additionalParameters(Map.of("nonce", "nonce-123"))
                .attributes(attrs -> attrs.put("registration_id", "google"))
                .build();

        var saveReq = new MockHttpServletRequest();
        var saveRes = new MockHttpServletResponse();
        repo.saveAuthorizationRequest(original, saveReq, saveRes);

        String setCookie = saveRes.getHeader(HttpHeaders.SET_COOKIE);
        assertNotNull(setCookie);
        assertTrue(setCookie.contains(HttpCookieOAuth2AuthorizationRequestRepository.COOKIE_NAME + "="));
        assertTrue(setCookie.contains("HttpOnly"));
        assertTrue(setCookie.contains("SameSite=Lax"));
        assertNull(saveReq.getSession(false));

        String cookieValue = extrairValorCookie(setCookie);
        var loadReq = new MockHttpServletRequest();
        loadReq.setCookies(new Cookie(HttpCookieOAuth2AuthorizationRequestRepository.COOKIE_NAME, cookieValue));

        OAuth2AuthorizationRequest loaded = repo.loadAuthorizationRequest(loadReq);
        assertNotNull(loaded);
        assertEquals(original.getAuthorizationUri(), loaded.getAuthorizationUri());
        assertEquals(original.getClientId(), loaded.getClientId());
        assertEquals(original.getRedirectUri(), loaded.getRedirectUri());
        assertEquals(original.getState(), loaded.getState());
        assertEquals(original.getScopes(), loaded.getScopes());
        assertEquals("google", loaded.getAttribute("registration_id"));
        assertEquals("nonce-123", loaded.getAdditionalParameters().get("nonce"));

        var removeRes = new MockHttpServletResponse();
        OAuth2AuthorizationRequest removed = repo.removeAuthorizationRequest(loadReq, removeRes);
        assertNotNull(removed);
        assertTrue(removeRes.getHeader(HttpHeaders.SET_COOKIE).contains("Max-Age=0"));
    }

    @Test
    void deveRejeitarCookieOAuth2Adulterado() {
        var repo = new HttpCookieOAuth2AuthorizationRequestRepository(SECRET);
        var req = new MockHttpServletRequest();
        req.setCookies(new Cookie(HttpCookieOAuth2AuthorizationRequestRepository.COOKIE_NAME, "payload.invalido.assinatura"));

        assertNull(repo.loadAuthorizationRequest(req));
    }

    private static String extrairValorCookie(String setCookieHeader) {
        String prefix = HttpCookieOAuth2AuthorizationRequestRepository.COOKIE_NAME + "=";
        int start = setCookieHeader.indexOf(prefix) + prefix.length();
        int end = setCookieHeader.indexOf(';', start);
        return end < 0 ? setCookieHeader.substring(start) : setCookieHeader.substring(start, end);
    }
}
