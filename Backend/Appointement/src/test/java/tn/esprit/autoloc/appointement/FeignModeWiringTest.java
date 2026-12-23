package tn.esprit.autoloc.appointement;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import tn.esprit.autoloc.appointement.client.FeignGarageClientAdapter;
import tn.esprit.autoloc.appointement.client.FeignVehicleClientAdapter;
import tn.esprit.autoloc.appointement.client.GarageClient;
import tn.esprit.autoloc.appointement.client.VehicleClient;
import tn.esprit.autoloc.appointement.client.feign.GarageFeignClient;
import tn.esprit.autoloc.appointement.client.feign.VehicleFeignClient;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = "autohub.clients.mode=eureka")
class FeignModeWiringTest {

    @Autowired
    private ApplicationContext context;

    @Autowired
    private GarageClient garageClient;

    @Autowired
    private VehicleClient vehicleClient;

    @Test
    void eurekaModeWiresOpenFeignAdapters() {
        assertInstanceOf(FeignGarageClientAdapter.class, garageClient);
        assertInstanceOf(FeignVehicleClientAdapter.class, vehicleClient);
        assertNotNull(context.getBean(GarageFeignClient.class));
        assertNotNull(context.getBean(VehicleFeignClient.class));
    }
}
