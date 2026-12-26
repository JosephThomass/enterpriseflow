package dev.enterpriseflow.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication(scanBasePackages = "dev.enterpriseflow")
@ConfigurationPropertiesScan("dev.enterpriseflow")
public class EnterpriseFlowApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(EnterpriseFlowApiApplication.class, args);
    }
}
