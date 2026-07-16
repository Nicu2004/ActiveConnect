package org.example.backend.security;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    @Autowired
    private JwtService jwtService;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        final String authHeader = request.getHeader("Authorization") != null ?
                request.getHeader("Authorization") :
                request.getHeader("authorization");

        // 1. Check if the header contains our Bearer token
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }
        // Inside JwtAuthenticationFilter.java -> doFilterInternal
        String header = request.getHeader("Authorization");
        System.out.println("DEBUG: Request " + request.getRequestURI() + " | Header: " + header);

        if (header == null || !header.startsWith("Bearer ")) {
            System.out.println("DEBUG: No valid JWT header found for this request!");
            filterChain.doFilter(request, response); // This causes the crash later!
            return;
        }

        try {
            // 2. Extract token and email
            final String jwt = authHeader.substring(7);

            // Using your existing JwtService to parse the token.
            // Note: You may need to add an extractEmail() method to your JwtService
            // if you haven't already. Example: Jwts.parserBuilder().setSigningKey(key).build().parseClaimsJws(token).getBody().getSubject()
            final String userEmail = jwtService.extractEmail(jwt);

            // 3. If email is present and no one is currently authenticated in this thread
            if (userEmail != null && SecurityContextHolder.getContext().getAuthentication() == null) {

                // If token is valid, tell Spring Security the user is authenticated!
                if (jwtService.isTokenValid(jwt)) {
                    UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                            userEmail,
                            null,
                            new ArrayList<>() // Add roles here if you have them
                    );

                    authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

                    // Lock the user into the Security Context
                    SecurityContextHolder.getContext().setAuthentication(authToken);
                }
            }
        } catch (Exception e) {
            // If the token is expired or malformed, we just reject the request
            System.out.println("JWT Verification failed: " + e.getMessage());
        }

        // 4. Continue the request
        filterChain.doFilter(request, response);
    }
}