package com.example.order_tracking;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "INTERNAL_SERVICE_SECRET=test-secret"
})
class OrderTrackingApplicationTests {

    @Test
    void contextLoads() {
    }
}