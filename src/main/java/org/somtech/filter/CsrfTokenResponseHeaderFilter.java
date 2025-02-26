package org.somtech.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Filter to include the CSRF token in response headers for easy access by SPAs.
 * This allows SPAs to retrieve the token from the response header and use it
 * in subsequent requests.
 */
public class CsrfTokenResponseHeaderFilter extends OncePerRequestFilter {

    /**
     * If a CSRF token is available in the request, this filter will add it to the
     * response headers to make it accessible to JavaScript clients.
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        CsrfToken csrfToken = (CsrfToken) request.getAttribute(CsrfToken.class.getName());

        if (csrfToken != null) {
            // Add CSRF token to response headers
            response.setHeader("X-CSRF-HEADER", csrfToken.getHeaderName());
            response.setHeader("X-CSRF-PARAM", csrfToken.getParameterName());
            response.setHeader("X-CSRF-TOKEN", csrfToken.getToken());
        }

        filterChain.doFilter(request, response);
    }
}