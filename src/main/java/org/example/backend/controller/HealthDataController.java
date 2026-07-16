package org.example.backend.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.backend.model.User;
import org.example.backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/health")
public class HealthDataController {

    @Autowired
    private UserRepository userRepository;

    @GetMapping("/sync")
    public ResponseEntity<?> getGoogleHealthData(Authentication authentication) {

        // 1. Who is asking? (Spring knows this because of your JWT Filter)
        String email = authentication.getName();

        // 2. Look them up in the DB
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        // 3. Grab their secret Google key
        String googleAccessToken = user.getGoogleAccessToken();

        if (googleAccessToken == null || googleAccessToken.isEmpty()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body("Google account not linked or token missing.");
        }

        // 4. Use the token to talk to Google Fit
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(googleAccessToken); // Attach the DB token here!
        headers.setContentType(MediaType.APPLICATION_JSON);

        // Calculate today's time in milliseconds (Midnight to right now)
        long endTimeMillis = System.currentTimeMillis();
        long startTimeMillis = java.time.LocalDate.now()
                .atStartOfDay(java.time.ZoneId.systemDefault())
                .toInstant().toEpochMilli();

        String googleFitUrl = "https://www.googleapis.com/fitness/v1/users/me/dataset:aggregate";

        // Requesting Steps
        String requestBody = String.format("""
            {
              "aggregateBy": [{
                "dataTypeName": "com.google.step_count.delta",
                "dataSourceId": "derived:com.google.step_count.delta:com.google.android.gms:estimated_steps"
              }],
              "bucketByTime": { "durationMillis": 86400000 },
              "startTimeMillis": %d,
              "endTimeMillis": %d
            }
            """, startTimeMillis, endTimeMillis);

        HttpEntity<String> entity = new HttpEntity<>(requestBody, headers);
        RestTemplate restTemplate = new RestTemplate();

        try {
            ResponseEntity<String> response = restTemplate.exchange(
                    googleFitUrl,
                    HttpMethod.POST,
                    entity,
                    String.class
            );

            // 1. Convert Google's raw String response into a navigable JSON tree
            ObjectMapper mapper = new ObjectMapper();
            JsonNode rootNode = mapper.readTree(response.getBody());

            int dailySteps = 0;

            // 2. Carefully dig through Google's nested arrays
            try {
                JsonNode points = rootNode.path("bucket").get(0)
                        .path("dataset").get(0)
                        .path("point");

                // If the user has walked today, grab the value
                if (points.isArray() && !points.isEmpty()) {
                    dailySteps = points.get(0).path("value").get(0).path("intVal").asInt();
                }
            } catch (Exception e) {
                System.out.println("No steps found for today, defaulting to 0");
            }

            // 3. Package it into a clean format for React
            Map<String, Integer> cleanData = new HashMap<>();
            cleanData.put("steps", dailySteps);
            // You can add caloriesBurned here later!
            cleanData.put("caloriesBurned", 0);

            // 4. Send the clean object to the frontend
            return ResponseEntity.ok(cleanData);

        } catch (HttpStatusCodeException e) {
            // THIS WILL PRINT GOOGLE'S EXACT COMPLAINT IN YOUR TERMINAL
            System.err.println("🚨 GOOGLE API ERROR 🚨");
            System.err.println(e.getResponseBodyAsString());

            return ResponseEntity.status(e.getStatusCode())
                    .body("Google blocked the request. Check terminal logs.");
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Internal server error.");
        }

    }
}