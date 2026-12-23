package tn.esprit.autoloc.appointement.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Configuration;

/**
 * Active OpenFeign uniquement lorsque autohub.clients.mode=eureka.
 * En mode stub (par défaut), seuls StubGarageClient et StubVehicleClient sont chargés.
 */
@Configuration
@ConditionalOnProperty(name = "autohub.clients.mode", havingValue = "eureka")
@EnableFeignClients(basePackages = "tn.esprit.autoloc.appointement.client.feign")
public class FeignConfig {
}
