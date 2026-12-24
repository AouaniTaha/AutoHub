package tn.esprit.autoloc.appointement;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tn.esprit.autoloc.appointement.config.InstanceHeaderFilter;
import tn.esprit.autoloc.appointement.config.OpenApiConfig;
import io.swagger.v3.oas.models.OpenAPI;

import static org.junit.jupiter.api.Assertions.*;

class DemoHelpersTest {

    @Test
    void instanceHeaderFilterSetsPortHeader() throws Exception {
        InstanceHeaderFilter filter = new InstanceHeaderFilter("8094");
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/appointments");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertEquals("8094", response.getHeader(InstanceHeaderFilter.HEADER_NAME));
    }

    @Test
    void openApiConfigPopulatesMetadataAndOptionalServer() {
        OpenApiConfig config = new OpenApiConfig();

        OpenAPI defaultApi = config.appointmentOpenAPI("");
        assertEquals("AutoHub — Appointment Service API", defaultApi.getInfo().getTitle());
        assertNull(defaultApi.getServers());

        OpenAPI gatewayApi = config.appointmentOpenAPI("http://100.67.163.37:8090");
        assertNotNull(gatewayApi.getServers());
        assertEquals("http://100.67.163.37:8090", gatewayApi.getServers().get(0).getUrl());
    }
}
