package tn.esprit.autoloc.appointement;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class AppointementApplication {

    public static void main(String[] args) {
        SpringApplication.run(AppointementApplication.class, args);
    }

}
