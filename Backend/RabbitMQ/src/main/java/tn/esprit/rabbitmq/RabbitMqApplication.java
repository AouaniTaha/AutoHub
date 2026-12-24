package tn.esprit.rabbitmq;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
<<<<<<<< HEAD:Backend/RabbitMQ/src/main/java/tn/esprit/rabbitmq/RabbitMqApplication.java
public class RabbitMqApplication {
========
@EnableFeignClients(basePackages = "tn.esprit.autoloc.listings.client")
@EnableScheduling            // A2 : expiration automatique des reservations
@ConfigurationPropertiesScan // ListingsProperties
public class ListingsApplication {
>>>>>>>> Listings:Backend/Listings/src/main/java/tn/esprit/autoloc/listings/ListingsApplication.java

    public static void main(String[] args) {
        SpringApplication.run(RabbitMqApplication.class, args);
    }

}
