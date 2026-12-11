package tn.esprit.autoloc.garage;

import feign.FeignException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.esprit.autoloc.garage.client.VehicleClient;
import tn.esprit.autoloc.garage.client.VehicleNotFoundException;
import tn.esprit.autoloc.garage.client.dto.BrandDto;
import tn.esprit.autoloc.garage.client.dto.ModelDto;
import tn.esprit.autoloc.garage.client.dto.VehicleDto;
import tn.esprit.autoloc.garage.domain.Garage;
import tn.esprit.autoloc.garage.domain.Mechanic;
import tn.esprit.autoloc.garage.domain.Qualification;
import tn.esprit.autoloc.garage.domain.ServiceOffer;
import tn.esprit.autoloc.garage.service.VehicleService;
import tn.esprit.autoloc.garage.web.dto.EligibilityResponse;
import tn.esprit.autoloc.garage.web.dto.Recommendation;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VehicleServiceTest {

    private VehicleClient client;
    private VehicleService service;
    private Garage garage;

    @BeforeEach
    void setUp() {
        client = new VehicleClient() {
            @Override public VehicleDto vehicle(long id) { return new VehicleDto(1L, "VIN", "TUN-101", 12_000, BigDecimal.TEN, "White", "AVAILABLE", "d", true, 1L); }
            @Override public ModelDto model(long id) { return new ModelDto(1L, "Corolla", "2022", "Hybrid", "Automatic", 1800, 1L); }
            @Override public BrandDto brand(long id) { return new BrandDto(1L, "Toyota", "Japan", "d"); }
        };
        service = new VehicleService(client);

        garage = new Garage();
        garage.setId(UUID.randomUUID());
        garage.setNom("Test Garage");
        garage.setMarques(List.of("toyota"));

        ServiceOffer oil = new ServiceOffer();
        oil.setServiceTypeCode("VIDANGE");
        oil.setNom("Vidange");
        oil.setPrix(new BigDecimal("80.00"));
        oil.setDureeMin(45);
        oil.setActive(true);
        ServiceOffer brakes = new ServiceOffer();
        brakes.setServiceTypeCode("FREINAGE");
        brakes.setNom("Freinage");
        brakes.setPrix(new BigDecimal("150.00"));
        brakes.setDureeMin(90);
        brakes.setActive(true);
        garage.setServices(List.of(oil, brakes));

        Mechanic m = new Mechanic();
        m.setNom("Ali");
        m.setDisponible(true);
        Qualification q = new Qualification();
        q.setServiceTypeCode("VIDANGE");
        m.setQualifications(List.of(q));
        garage.setMechanics(List.of(m));
    }

    @Test
    void eligibilityResolvesBrandAndMissingQualifications() {
        EligibilityResponse r = service.eligibility(garage, 1L);

        assertThat(r.brand()).isEqualTo("Toyota");
        assertThat(r.model()).isEqualTo("Corolla");
        assertThat(r.compatible()).isTrue();
        assertThat(r.degraded()).isFalse();
        assertThat(r.requiredServiceTypes()).containsExactly("VIDANGE", "FREINAGE");
        assertThat(r.qualifiedServiceTypes()).containsExactly("VIDANGE");
        assertThat(r.missingServiceTypes()).containsExactly("FREINAGE");
    }

    @Test
    void brandComparisonIgnoresCase() {
        assertThat(service.eligibility(garage, 1L).compatible()).isTrue();
    }

    @Test
    void incompatibleBrandIsReported() {
        garage.setMarques(List.of("Peugeot"));
        assertThat(service.eligibility(garage, 1L).compatible()).isFalse();
    }

    @Test
    void vehicleDownDegradesInsteadOfFailing() {
        client = new VehicleClient() {
            @Override public VehicleDto vehicle(long id) { throw new RuntimeException("connection refused"); }
            @Override public ModelDto model(long id) { return null; }
            @Override public BrandDto brand(long id) { return null; }
        };
        service = new VehicleService(client);

        EligibilityResponse r = service.eligibility(garage, 1L);

        assertThat(r.degraded()).isTrue();
        assertThat(r.compatible()).isFalse();
        assertThat(r.brand()).isNull();
    }

    @Test
    void unknownVehicleRaisesNotFound() {
        client = new VehicleClient() {
            @Override public VehicleDto vehicle(long id) { throw feignNotFound(); }
            @Override public ModelDto model(long id) { return null; }
            @Override public BrandDto brand(long id) { return null; }
        };
        service = new VehicleService(client);

        assertThatThrownBy(() -> service.eligibility(garage, 99L))
                .isInstanceOf(VehicleNotFoundException.class);
    }

    @Test
    void recommendationsFollowMileageIntervals() {
        assertThat(codes(12_000)).containsExactly("VIDANGE");
        assertThat(codes(20_000)).containsExactly("VIDANGE");
        assertThat(codes(45_000)).containsExactly("VIDANGE", "FREINAGE");
    }

    @Test
    void recommendationsSkipServicesNobodyIsQualifiedFor() {
        List<Recommendation> recs = service.recommendations(garage, 1L, 5);
        assertThat(recs).allMatch(r -> r.serviceTypeCode().equals("VIDANGE"));
    }

    @Test
    void recommendationsDegradeToEmptyWhenVehicleDown() {
        client = new VehicleClient() {
            @Override public VehicleDto vehicle(long id) { throw new RuntimeException("down"); }
            @Override public ModelDto model(long id) { return null; }
            @Override public BrandDto brand(long id) { return null; }
        };
        service = new VehicleService(client);
        assertThat(service.recommendations(garage, 1L, 5)).isEmpty();
    }

    private List<String> codes(int mileage) {
        VehicleClient mileageClient = new VehicleClient() {
            @Override public VehicleDto vehicle(long id) { return new VehicleDto(1L, "VIN", "P", mileage, BigDecimal.TEN, "W", "AVAILABLE", "d", true, 1L); }
            @Override public ModelDto model(long id) { return new ModelDto(1L, "Corolla", "2022", "Hybrid", "Automatic", 1800, 1L); }
            @Override public BrandDto brand(long id) { return new BrandDto(1L, "Toyota", "Japan", "d"); }
        };
        // Qualification filter is covered separately; qualify for every code here so
        // this test isolates the mileage -> service mapping.
        Mechanic qualifiedForAll = new Mechanic();
        qualifiedForAll.setNom("All");
        qualifiedForAll.setDisponible(true);
        qualifiedForAll.setQualifications(List.of(
                qualification("VIDANGE"), qualification("REVISION"), qualification("FREINAGE")));
        garage.setMechanics(List.of(qualifiedForAll));

        return new VehicleService(mileageClient).recommendations(garage, 1L, 5)
                .stream().map(Recommendation::serviceTypeCode).toList();
    }


    private static Qualification qualification(String code) {
        Qualification q = new Qualification();
        q.setServiceTypeCode(code);
        return q;
    }

    private static FeignException feignNotFound() {
        return feign.FeignException.errorStatus("VehicleClient#vehicle",
                feign.Response.builder().status(404).reason("Not Found")
                        .request(feign.Request.create(feign.Request.HttpMethod.GET, "http://vehicles/api/vehicles/99",
                                java.util.Map.of(), null, null, null))
                        .headers(java.util.Map.of()).build());
    }
}
