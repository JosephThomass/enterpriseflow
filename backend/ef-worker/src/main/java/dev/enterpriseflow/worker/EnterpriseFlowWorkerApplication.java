package dev.enterpriseflow.worker;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication(scanBasePackages = "dev.enterpriseflow")
@ConfigurationPropertiesScan("dev.enterpriseflow")
public class EnterpriseFlowWorkerApplication {

    public static void main(String[] args) {
        SpringApplication.run(EnterpriseFlowWorkerApplication.class, args);
    }
}
