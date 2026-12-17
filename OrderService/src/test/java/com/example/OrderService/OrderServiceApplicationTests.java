
package com.example.OrderService;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
    "INTERNAL_SERVICE_SECRET=test-internal-secret"
})
class OrderServiceApplicationTests {

    @Test
    void contextLoads() {
    }
}
