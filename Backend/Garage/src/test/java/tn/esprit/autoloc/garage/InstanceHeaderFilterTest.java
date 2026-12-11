package tn.esprit.autoloc.garage;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "server.port=8085")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InstanceHeaderFilterTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void headerIsPresentOnSuccess() throws Exception {
        mvc.perform(get("/api/garages"))
           .andExpect(status().isOk())
           .andExpect(header().string("X-Garage-Instance", "8085"));
    }

    @Test
    void headerIsPresentOnNotFound() throws Exception {
        mvc.perform(get("/api/garages/00000000-0000-0000-0000-000000000000"))
           .andExpect(header().string("X-Garage-Instance", "8085"));
    }
}
