package com.example.AichatBotService.Service;

import org.springframework.stereotype.Service;

@Service
public class MockAIService {

    public String generateResponse(String message) {

        String input = message.toLowerCase();

        if (input.contains("hello") || input.contains("hi")) {
            return "Hello! Welcome to GreenNest. "
                    + "How can I help you with plants today?";
        }

        if (input.contains("indoor")) {
            return "Some popular indoor plants are Snake Plant, "
                    + "Money Plant and Peace Lily.";
        }

        if (input.contains("water")) {
            return "Most indoor plants need watering when "
                    + "the top layer of soil becomes dry. "
                    + "Avoid overwatering.";
        }

        if (input.contains("sunlight")) {
            return "Snake Plants and ZZ Plants can tolerate "
                    + "low-light conditions. Their growth may "
                    + "still benefit from indirect light.";
        }

        return "Welcome to GreenNest! I can help you with "
                + "plant recommendations, watering, sunlight "
                + "and plant care. What would you like to know?";
    }
}

