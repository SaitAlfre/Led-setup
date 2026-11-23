package com.ejemplo.pantallasled;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class LedSetupApplication {

    public static void main(String[] args) {
        SpringApplication.run(LedSetupApplication.class, args);
    }
}
