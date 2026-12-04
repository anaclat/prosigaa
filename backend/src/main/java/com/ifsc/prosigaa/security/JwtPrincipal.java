package com.ifsc.prosigaa.security;

public record JwtPrincipal(Long userId, String email, String role) {
}
