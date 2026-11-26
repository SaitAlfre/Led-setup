package com.ejemplo.pantallasled;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class SaDuJoErLedSetupApplication {

    public static void main(String[] saDuJoErArgs) {
        SpringApplication.run(SaDuJoErLedSetupApplication.class, saDuJoErArgs);
    }
}
