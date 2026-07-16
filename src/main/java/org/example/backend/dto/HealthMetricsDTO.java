package org.example.backend.dto;

public class HealthMetricsDTO {
    private int steps;
    private int caloriesBurned;
    // Add other fields (sleep, heart rate) as you expand the Google API call

    public HealthMetricsDTO(int steps, int caloriesBurned) {
        this.steps = steps;
        this.caloriesBurned = caloriesBurned;
    }

    // Getters and Setters
    public int getSteps() { return steps; }
    public void setSteps(int steps) { this.steps = steps; }
    public int getCaloriesBurned() { return caloriesBurned; }
    public void setCaloriesBurned(int caloriesBurned) { this.caloriesBurned = caloriesBurned; }
}