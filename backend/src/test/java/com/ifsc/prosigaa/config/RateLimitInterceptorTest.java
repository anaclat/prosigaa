package com.ifsc.prosigaa.config;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.junit.jupiter.api.Assertions.assertTrue;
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
                .andExpect(content().json("{\"erro\":\"Limite de requisições excedido\"}"))
                .andReturn()
                .getResponse();

        assertTrue(Long.parseLong(blockedResponse.getHeader("X-Rate-Limit-Retry-After-Seconds")) > 0);
    }

    @RestController
    public static class AuthController {
        @PostMapping("/usuario/login")
        public String login() {
            return "ok";
        }
    }
}
