package tn.esprit.autoloc.vehicle;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.netflix.eureka.EurekaInstanceConfigBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "eureka.client.register-with-eureka=false",
        "eureka.client.fetch-registry=false",
        "spring.rabbitmq.listener.simple.auto-startup=false"
})
@AutoConfigureMockMvc
class VehicleApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EurekaInstanceConfigBean eurekaInstanceConfig;

    @Test
    void contextLoadsAndRegistersNonLoopbackLanIp() {
        assertThat(eurekaInstanceConfig.getIpAddress()).isNotEqualTo("localhost");
        assertThat(eurekaInstanceConfig.getIpAddress()).isNotEqualTo("127.0.0.1");
        assertThat(eurekaInstanceConfig.getIpAddress()).doesNotStartWith("172.24.");
        assertThat(eurekaInstanceConfig.getIpAddress()).doesNotStartWith("192.168.184.");
        assertThat(eurekaInstanceConfig.getIpAddress()).doesNotStartWith("192.168.186.");
        assertThat(eurekaInstanceConfig.getInstanceId())
                .startsWith("vehicles:")
                .endsWith(":8082");
    }

    @Test
    void vehicleEndpointsReturnOkAndNever500OnInvalidRequests() throws Exception {
        mockMvc.perform(get("/api/vehicles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4));

        mockMvc.perform(get("/api/vehicles/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.service").value("vehicles"))
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/api/brands"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));

        mockMvc.perform(get("/api/models"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4));

        // Create after data.sql must succeed without PK collision (500)
        mockMvc.perform(post("/api/vehicles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "vin": "TESTVIN0000000001",
                                  "licensePlate": "TUN-999",
                                  "mileage": 1000,
                                  "price": 19999.99,
                                  "color": "Silver",
                                  "status": "AVAILABLE",
                                  "description": "Integration test vehicle",
                                  "available": true,
                                  "modelId": 1
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber());

        // Not found -> 404
        mockMvc.perform(get("/api/vehicles/99999"))
                .andExpect(status().isNotFound());

        // Type mismatch -> 400 (not 500)
        mockMvc.perform(get("/api/vehicles/invalid-id"))
                .andExpect(status().isBadRequest());

        // Missing query parameter -> 400 (not 500)
        mockMvc.perform(patch("/api/vehicles/1/availability"))
                .andExpect(status().isBadRequest());

        // Malformed JSON -> 400 (not 500)
        mockMvc.perform(post("/api/vehicles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid-json"))
                .andExpect(status().isBadRequest());

        // Unsupported method -> 405 (not 500)
        mockMvc.perform(delete("/api/vehicles"))
                .andExpect(status().isMethodNotAllowed());

        // Unknown route -> 404 (not 500)
        mockMvc.perform(get("/api/vehicles/unknown/subpath"))
                .andExpect(status().isNotFound());
    }
}
