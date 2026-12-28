package com.groundtruth;

import com.groundtruth.config.AppProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(AppProperties.class)
public class GroundTruthApplication {

    public static void main(String[] args) {
        SpringApplication.run(GroundTruthApplication.class, args);
    }
}
