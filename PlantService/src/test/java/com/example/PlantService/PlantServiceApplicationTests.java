package com.example.PlantService;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
    "INTERNAL_SERVICE_SECRET=test-internal-secret"
})
class PlantServiceApplicationTests {

    @Test
    void contextLoads() {
    }
}

