package com.bank.security.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockFilterChain;

class RateLimitFilterTest {

  @Test
  void allowsRequestsUntilConfiguredCapacityIsConsumed() throws Exception {
    RateLimitFilter filter = filter(true, 2, 60);

    MockHttpServletResponse firstResponse = invoke(filter, request("POST", "/api/auth/login", "192.0.2.10"));
    MockHttpServletResponse secondResponse = invoke(filter, request("POST", "/api/auth/login", "192.0.2.10"));
    MockHttpServletResponse thirdResponse = invoke(filter, request("POST", "/api/auth/login", "192.0.2.10"));

    assertThat(firstResponse.getStatus()).isEqualTo(200);
    assertThat(secondResponse.getStatus()).isEqualTo(200);
    assertThat(thirdResponse.getStatus()).isEqualTo(429);
    assertThat(thirdResponse.getContentAsString()).contains("Too Many Requests");
    assertThat(thirdResponse.getHeader("Retry-After")).isNotBlank();
  }

  @Test
  void keepsRateLimitBucketsSeparateForDifferentClientIps() throws Exception {
    RateLimitFilter filter = filter(true, 1, 60);

    MockHttpServletResponse firstClient = invoke(filter, request("POST", "/api/auth/login", "192.0.2.10"));
    MockHttpServletResponse secondClient = invoke(filter, request("POST", "/api/auth/login", "192.0.2.11"));

    assertThat(firstClient.getStatus()).isEqualTo(200);
    assertThat(secondClient.getStatus()).isEqualTo(200);
  }

  @Test
  void doesNotLimitUnmatchedPathsOrHttpMethods() throws Exception {
    RateLimitFilter filter = filter(true, 1, 60);

    invoke(filter, request("POST", "/api/auth/login", "192.0.2.10"));
    MockHttpServletResponse wrongMethod = invoke(filter, request("GET", "/api/auth/login", "192.0.2.10"));
    MockHttpServletResponse wrongPath = invoke(filter, request("POST", "/api/auth/register", "192.0.2.10"));

    assertThat(wrongMethod.getStatus()).isEqualTo(200);
    assertThat(wrongPath.getStatus()).isEqualTo(200);
  }

  @Test
  void disabledRateLimiterPassesRequestsThrough() throws Exception {
    RateLimitFilter filter = filter(false, 1, 60);

    invoke(filter, request("POST", "/api/auth/login", "192.0.2.10"));
    MockHttpServletResponse response = invoke(filter, request("POST", "/api/auth/login", "192.0.2.10"));

    assertThat(response.getStatus()).isEqualTo(200);
  }

  private static RateLimitFilter filter(boolean enabled, int capacity, int refillSeconds) {
    RateLimitProperties properties = new RateLimitProperties();
    properties.setEnabled(enabled);
    properties.setLogin(new RateLimitProperties.Rule(capacity, refillSeconds));
    return new RateLimitFilter(properties);
  }

  private static MockHttpServletRequest request(String method, String uri, String ip) {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setMethod(method);
    request.setRequestURI(uri);
    request.setRemoteAddr(ip);
    return request;
  }

  private static MockHttpServletResponse invoke(RateLimitFilter filter, MockHttpServletRequest request)
      throws Exception {
    MockHttpServletResponse response = new MockHttpServletResponse();
    filter.doFilter(request, response, new MockFilterChain());
    return response;
  }
}
