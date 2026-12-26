package dev.enterpriseflow.api.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.enterpriseflow.core.outbox.OutboxService;
import dev.enterpriseflow.core.transaction.TransactionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;

class SystemControllerTest {

    @Test
    @SuppressWarnings("unchecked")
    void infoReportsServiceNameAndUp() {
        SystemController controller = new SystemController("ef-api", mock(JdbcTemplate.class),
                mock(ObjectProvider.class), mock(OutboxService.class), mock(TransactionRepository.class), "", "kafka");

        SystemController.SystemInfo info = controller.info();

        assertThat(info.service()).isEqualTo("ef-api");
        assertThat(info.status()).isEqualTo("UP");
        assertThat(info.serverTime()).isNotNull();
    }
}
