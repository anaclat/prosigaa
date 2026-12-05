package com.ifsc.prosigaa.config;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RateLimitInterceptorTest {
    @Test
    void consumesAuthBucketAndReturns429WhenLimitIsExceeded() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new AuthController())
                .addInterceptors(new RateLimitInterceptor(1, 30, 100))
                .build();

        mockMvc.perform(post("/usuario/login").with(request -> {
                    request.setRemoteAddr("203.0.113.10");
                    return request;
                }))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Rate-Limit-Remaining", "0"));

        var blockedResponse = mockMvc.perform(post("/usuario/login").with(request -> {
                    request.setRemoteAddr("203.0.113.10");
                    return request;
                }))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("X-Rate-Limit-Remaining", "0"))
                .andExpect(header().string("X-Rate-Limit-Scope", "auth"))
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(content().json("{\"erro\":\"Limite de requisições excedido\"}"))
                .andReturn()
                .getResponse();

        assertTrue(Long.parseLong(blockedResponse.getHeader("X-Rate-Limit-Retry-After-Seconds")) > 0);
    }

    @Test
    void enforcesGlobalBucketAcrossDistinctClientIps() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new AuthController())
                .addInterceptors(new RateLimitInterceptor(2, 5, 30, 100))
                .build();

        mockMvc.perform(get("/postagens").with(req -> {
                    req.setRemoteAddr("198.51.100.1");
                    return req;
                }))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Rate-Limit-Remaining", "1"));

        mockMvc.perform(get("/postagens").with(req -> {
                    req.setRemoteAddr("198.51.100.2");
                    return req;
                }))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Rate-Limit-Remaining", "0"));

        mockMvc.perform(get("/postagens").with(req -> {
                    req.setRemoteAddr("198.51.100.3");
                    return req;
                }))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("X-Rate-Limit-Scope", "global"))
                .andExpect(header().string("X-Rate-Limit-Remaining", "0"))
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER));
    }

    @Test
    void appliesWriteProfileToPatchRequests() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new AuthController())
                .addInterceptors(new RateLimitInterceptor(100, 5, 1, 100))
                .build();

        mockMvc.perform(patch("/usuarios/1/papel").with(req -> {
                    req.setRemoteAddr("203.0.113.55");
                    return req;
                }))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Rate-Limit-Remaining", "0"));

        mockMvc.perform(patch("/usuarios/1/papel").with(req -> {
                    req.setRemoteAddr("203.0.113.55");
                    return req;
                }))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("X-Rate-Limit-Scope", "write"));
    }

    @RestController
    public static class AuthController {
        @PostMapping("/usuario/login")
        public String login() {
            return "ok";
        }

        @GetMapping("/postagens")
        public String listar() {
            return "ok";
        }

        @PatchMapping("/usuarios/1/papel")
        public String atualizarPapel() {
            return "ok";
        }
    }
}
