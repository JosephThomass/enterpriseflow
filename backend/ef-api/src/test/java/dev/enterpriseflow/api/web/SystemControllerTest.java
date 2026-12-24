package dev.enterpriseflow.api.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SystemControllerTest {

    @Test
    void infoReportsServiceNameAndUp() {
        SystemController controller = new SystemController("ef-api");

        SystemController.SystemInfo info = controller.info();

        assertThat(info.service()).isEqualTo("ef-api");
        assertThat(info.status()).isEqualTo("UP");
        assertThat(info.serverTime()).isNotNull();
    }
}
