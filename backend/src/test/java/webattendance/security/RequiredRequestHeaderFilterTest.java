package webattendance.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequiredRequestHeaderFilterTest {
    private final RequiredRequestHeaderFilter filter = new RequiredRequestHeaderFilter();

    @Test
    void rejectsWritesWithoutTheRequiredHeader() throws Exception {
        var request = new MockHttpServletRequest("POST", "/api/v1/workers");
        var response = new MockHttpServletResponse();
        var chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertEquals(403, response.getStatus());
        assertTrue(response.getContentType().startsWith("application/problem+json"));
        assertNull(chain.getRequest());
    }

    @Test
    void acceptsWritesWithTheHeaderAndAllowsReads() throws Exception {
        var write = new MockHttpServletRequest("PUT", "/api/v1/schedule");
        write.addHeader(RequiredRequestHeaderFilter.HEADER, RequiredRequestHeaderFilter.VALUE);
        var writeChain = new MockFilterChain();
        filter.doFilter(write, new MockHttpServletResponse(), writeChain);
        assertNotNull(writeChain.getRequest());

        var readChain = new MockFilterChain();
        filter.doFilter(new MockHttpServletRequest("GET", "/api/v1/schedule"),
                new MockHttpServletResponse(), readChain);
        assertNotNull(readChain.getRequest());
    }
}
