package org.example.backend.security; // Make sure this matches your actual package!

import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.example.backend.model.User;
import org.example.backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizationRequestRepository;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.web.client.RestTemplate;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.http.HttpStatus;



import java.util.Arrays;
import java.util.List;

import java.io.PrintWriter;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Optional;



@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Autowired
    UserRepository userRepository;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private JwtAuthenticationFilter jwtAuthFilter;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, OAuth2AuthorizedClientService clientService) throws Exception {
        http
                // 1. ADD THIS LINE: Turn on CORS using the Bean below
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))

                .csrf(AbstractHttpConfigurer::disable)
                .oauth2Login(oauth2 -> oauth2
                        .successHandler(oauth2SuccessHandler(clientService))
                        .authorizationEndpoint(auth -> auth.authorizationRequestRepository(new HttpSessionOAuth2AuthorizationRequestRepository()))
                )
                .addFilterBefore(jwtAuthFilter, org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(auth -> auth
                        // 1. Explicitly permit static resources (JS, CSS, images, JSON)
                        .requestMatchers("/", "/*.js", "/*.css", "/index.html", "/assets/**", "/error").permitAll()

                        // 2. Auth & WebSockets
                        .requestMatchers("/api/auth/**", "/oauth2/**", "/login/oauth2/**", "/ws/**").permitAll()

                        // 3. API - ONLY authenticated
                        .requestMatchers("/api/**").authenticated()

                        // 4. Everything else (React routes) - permitAll so the SPA can load
                        .anyRequest().permitAll()
                )// Adaugă asta în SecurityFilterChain
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, authException) -> {
                            // Dacă e un request de tip API, returnează 401, nu redirect la /login
                            if (request.getRequestURI().startsWith("/api/") || request.getRequestURI().startsWith("/login/oauth2/")) {
                                response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized");
                            } else {
                                // Pentru restul, lasă-l să meargă la SPA (dacă chiar e nevoie)
                                response.sendRedirect("/");
                            }
                        })
                )
                .exceptionHandling(exceptions -> exceptions
                        // This is a direct alternative to AntPathRequestMatcher
                        .defaultAuthenticationEntryPointFor(
                                new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
                                request -> request.getRequestURI().startsWith("/api/")
                        )
                );

        return http.build();
    }

    @Bean
    public AuthenticationSuccessHandler oauth2SuccessHandler(OAuth2AuthorizedClientService clientService) {
        return (request, response, authentication) -> {

            System.out.println("[oauth] committed at entry? " + response.isCommitted());
            String frontendUrl = "https://remotely-nontheosophic-larue.ngrok-free.dev";

            try {
                OAuth2User oAuth2User = (OAuth2User) authentication.getPrincipal();
                OAuth2AuthenticationToken oauthToken = (OAuth2AuthenticationToken) authentication;

                String email = oAuth2User.getAttribute("email");
                String name = oAuth2User.getAttribute("name");
                String forename = oAuth2User.getAttribute("given_name");

                String clientRegistrationId = oauthToken.getAuthorizedClientRegistrationId().toUpperCase();

                // Fallback if needed
                if (name == null) {
                    name = email;
                }

                // Fetch the external Access & Refresh Tokens
                OAuth2AuthorizedClient client = clientService.loadAuthorizedClient(
                        oauthToken.getAuthorizedClientRegistrationId(),
                        oauthToken.getName());

                String accessToken = client.getAccessToken().getTokenValue();

                String refreshToken = null;
                if (client.getRefreshToken() != null) {
                    refreshToken = client.getRefreshToken().getTokenValue();
                }

                // Fetch the birthdate based on the provider
                LocalDate birthdate = "GOOGLE".equals(clientRegistrationId)
                        ? fetchGoogleBirthdate(accessToken) : null;
                System.out.println("[oauth] committed after birthday? " + response.isCommitted());

                // DB Check: Find existing user or create a new one
                String finalName = name;
                User user = userRepository.findByEmail(email).orElseGet(() -> {
                    User newUser = new User();
                    newUser.setEmail(email);
                    newUser.setName(finalName);
                    newUser.setForename(forename);
                    newUser.setBirthDate(birthdate);
                    newUser.setAuthProvider(clientRegistrationId);
                    return newUser;
                });

                // Save the keys to the castle
                user.setGoogleAccessToken(accessToken);
                if (refreshToken != null) {
                    user.setGoogleRefreshToken(refreshToken);
                }
                userRepository.save(user);

                // Generate the Real Custom JWT
                String realJwt = jwtService.generateToken(email, name);

                // Safely invalidate the OAuth2 session
                HttpSession session = request.getSession(false);
                if (session != null) {
                    session.invalidate();
                }
                System.out.println("[oauth] committed before redirect? " + response.isCommitted());
                response.sendRedirect(frontendUrl + "/auth-callback?token=" + realJwt);
                // Redirect to frontend with the custom JWT
                if (!response.isCommitted()) {
                    response.sendRedirect(frontendUrl + "/auth-callback?token=" + realJwt);
                }

            } catch (Exception e) {
                e.printStackTrace();
                // Redirect to the frontend with an error parameter instead of printing raw HTML
                if (!response.isCommitted()) {
                    response.sendRedirect(frontendUrl + "/auth-callback?error=auth_failed");
                }
            }
        };
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();

        // Add BOTH URLs here. This is the SINGLE source of truth for CORS.
        configuration.setAllowedOrigins(Arrays.asList(
                "http://localhost:5173",
                "https://remotely-nontheosophic-larue.ngrok-free.dev"
        ));

        configuration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "DELETE", "OPTIONS"));

        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    private LocalDate fetchGoogleBirthdate(String accessToken) {
        try {
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = new HttpHeaders();
            headers.setBearerAuth(accessToken);
            HttpEntity<String> entity = new HttpEntity<>("", headers);

            String url = "https://people.googleapis.com/v1/people/me?personFields=birthdays";

            // Let Spring's Jackson mapper turn the JSON into an easily traversable node
            ResponseEntity<JsonNode> response = restTemplate.exchange(url, HttpMethod.GET, entity, JsonNode.class);
            JsonNode birthdays = response.getBody().path("birthdays");

            if (birthdays.isArray() && !birthdays.isEmpty()) {
                JsonNode dateNode = birthdays.get(0).path("date");

                int year = dateNode.path("year").asInt(0);
                int month = dateNode.path("month").asInt(1);
                int day = dateNode.path("day").asInt(1);

                // Google users can hide their birth year. Ensure we have one before creating the LocalDate.
                if (year > 0) {
                    return LocalDate.of(year, month, day);
                }
            }
        } catch (Exception e) {
            System.out.println("Could not fetch Google birthday: " + e.getMessage());
        }
        return null; // Return null gracefully if user kept it private
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(); // default strength 10; pass e.g. (12) for slower/stronger
    }

}