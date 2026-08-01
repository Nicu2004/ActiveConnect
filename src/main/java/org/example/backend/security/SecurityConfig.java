package org.example.backend.security;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.example.backend.model.User;
import org.example.backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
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
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import java.util.Arrays;
import java.util.List;
import java.time.LocalDate;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Autowired
    UserRepository userRepository;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private JwtAuthenticationFilter jwtAuthFilter;

    // NEW: pulled from application-{profile}.properties
    @Value("${app.frontend-url}")
    private String frontendUrl;

    @Value("${app.cors.allowed-origins}")
    private String[] allowedOrigins;

    @Bean
    public AuthenticationFailureHandler oauth2FailureHandler() {
        return (request, response, exception) -> {
            exception.printStackTrace(); // so you can see the real cause in your console
            response.sendRedirect(frontendUrl + "/auth-callback?error=oauth_failed");
        };
    }
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, OAuth2AuthorizedClientService clientService) throws Exception {
        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(AbstractHttpConfigurer::disable)
                .oauth2Login(oauth2 -> oauth2
                        .successHandler(oauth2SuccessHandler(clientService))
                        .failureHandler(oauth2FailureHandler())
                        .authorizationEndpoint(auth -> auth.authorizationRequestRepository(new HttpSessionOAuth2AuthorizationRequestRepository()))
                )
                .addFilterBefore(jwtAuthFilter, org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/", "/*.js", "/*.css", "/index.html", "/assets/**", "/error").permitAll()
                        .requestMatchers("/api/auth/**", "/oauth2/**", "/login/oauth2/**", "/ws/**").permitAll()
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().permitAll()
                )
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, authException) -> {
                            if (request.getRequestURI().startsWith("/api/") || request.getRequestURI().startsWith("/login/oauth2/")) {
                                response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized");
                            } else {
                                response.sendRedirect("/");
                            }
                        })
                )
                .exceptionHandling(exceptions -> exceptions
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
            // frontendUrl now comes from the injected field, no hardcoding

            try {
                OAuth2User oAuth2User = (OAuth2User) authentication.getPrincipal();
                OAuth2AuthenticationToken oauthToken = (OAuth2AuthenticationToken) authentication;

                String email = oAuth2User.getAttribute("email");
                String name = oAuth2User.getAttribute("name");
                String forename = oAuth2User.getAttribute("given_name");

                String clientRegistrationId = oauthToken.getAuthorizedClientRegistrationId().toUpperCase();

                if (name == null) {
                    name = email;
                }

                OAuth2AuthorizedClient client = clientService.loadAuthorizedClient(
                        oauthToken.getAuthorizedClientRegistrationId(),
                        oauthToken.getName());

                String accessToken = client.getAccessToken().getTokenValue();

                String refreshToken = null;
                if (client.getRefreshToken() != null) {
                    refreshToken = client.getRefreshToken().getTokenValue();
                }

                LocalDate birthdate = "GOOGLE".equals(clientRegistrationId)
                        ? fetchGoogleBirthdate(accessToken) : null;
                System.out.println("[oauth] committed after birthday? " + response.isCommitted());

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

                user.setGoogleAccessToken(accessToken);
                if (refreshToken != null) {
                    user.setGoogleRefreshToken(refreshToken);
                }
                userRepository.save(user);

                String realJwt = jwtService.generateToken(email, name);

                HttpSession session = request.getSession(false);
                if (session != null) {
                    session.invalidate();
                }
                System.out.println("[oauth] committed before redirect? " + response.isCommitted());
                if (!response.isCommitted()) {
                    response.sendRedirect(frontendUrl + "/auth-callback?token=" + realJwt);
                }

            } catch (Exception e) {
                e.printStackTrace();
                if (!response.isCommitted()) {
                    response.sendRedirect(frontendUrl + "/auth-callback?error=auth_failed");
                }
            }
        };
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();

        configuration.setAllowedOrigins(Arrays.asList(allowedOrigins));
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

            ResponseEntity<JsonNode> response = restTemplate.exchange(url, HttpMethod.GET, entity, JsonNode.class);
            JsonNode birthdays = response.getBody().path("birthdays");

            if (birthdays.isArray() && !birthdays.isEmpty()) {
                JsonNode dateNode = birthdays.get(0).path("date");

                int year = dateNode.path("year").asInt(0);
                int month = dateNode.path("month").asInt(1);
                int day = dateNode.path("day").asInt(1);

                if (year > 0) {
                    return LocalDate.of(year, month, day);
                }
            }
        } catch (Exception e) {
            System.out.println("Could not fetch Google birthday: " + e.getMessage());
        }
        return null;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}