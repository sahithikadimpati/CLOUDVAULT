package com.cloudvault.config;

import jakarta.servlet.FilterChain;

import org.junit.jupiter.api.Test;

import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.*;

class RateLimitFilterTest {

    @Test
    void registrationShouldBlockSixthRequest() throws Exception {

        RateLimitFilter filter = new RateLimitFilter(true);

        for (int i = 1; i <= 5; i++) {

            MockHttpServletRequest request =
                    createRequest("/api/auth/register");

            MockHttpServletResponse response =
                    new MockHttpServletResponse();

            filter.doFilter(request, response, emptyChain());

            assertEquals(200, response.getStatus() == 200
                    ? response.getStatus()
                    : 400);
            assertEquals("5",
                    response.getHeader("X-RateLimit-Limit"));
        }

        MockHttpServletRequest request =
                createRequest("/api/auth/register");

        MockHttpServletResponse response =
                new MockHttpServletResponse();

        filter.doFilter(request, response, emptyChain());

        assertEquals(429, response.getStatus());
        assertEquals("5",
                response.getHeader("X-RateLimit-Limit"));
        assertEquals("0",
                response.getHeader("X-RateLimit-Remaining"));
        assertNotNull(response.getHeader("Retry-After"));
    }

    @Test
    void generalApiShouldBlock121stRequest() throws Exception {

        RateLimitFilter filter = new RateLimitFilter(true);

        for (int i = 1; i <= 120; i++) {

            MockHttpServletRequest request =
                    createRequest("/api/files");

            MockHttpServletResponse response =
                    new MockHttpServletResponse();

            filter.doFilter(request, response, emptyChain());

            assertEquals("120",
                    response.getHeader("X-RateLimit-Limit"));
        }

        MockHttpServletRequest request =
                createRequest("/api/files");

        MockHttpServletResponse response =
                new MockHttpServletResponse();

        filter.doFilter(request, response, emptyChain());

        assertEquals(429, response.getStatus());
        assertEquals("120",
                response.getHeader("X-RateLimit-Limit"));
        assertEquals("0",
                response.getHeader("X-RateLimit-Remaining"));
    }

    private MockHttpServletRequest createRequest(String path) {

        MockHttpServletRequest request =
                new MockHttpServletRequest();

        request.setRequestURI(path);
        request.setRemoteAddr("192.168.1.100");

        return request;
    }

    private FilterChain emptyChain() {
        return (request, response) -> {
            ((jakarta.servlet.http.HttpServletResponse) response)
                    .setStatus(200);
        };
    }
}