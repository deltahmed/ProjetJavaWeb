package fr.projet.philo.etape7.master;

import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(name = "graph.role", havingValue = "MASTER")
public class MasterConfig {

    @Bean
    WorkerRegistry registry(@Value("${graph.heartbeat-timeout-ms:3000}") long timeoutMs) {
        return new WorkerRegistry(Clock.systemUTC(), timeoutMs);
    }

    @Bean(destroyMethod = "close")
    HttpTaskTransport transport(@Value("${graph.task-timeout-ms:10000}") long timeoutMs) {
        return new HttpTaskTransport(timeoutMs);
    }

    @Bean(destroyMethod = "close")
    JobService jobService(WorkerRegistry registry, TaskTransport transport,
                          @Value("${graph.task-timeout-ms:10000}") long taskTimeoutMs,
                          @Value("${graph.speculative-after-ms:4000}") long speculativeMs,
                          @Value("${graph.max-attempts:4}") int maxAttempts) {
        return new JobService(registry, transport, taskTimeoutMs, speculativeMs, maxAttempts);
    }
}
