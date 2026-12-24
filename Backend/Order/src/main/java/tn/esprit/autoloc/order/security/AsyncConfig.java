package tn.esprit.autoloc.order.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.concurrent.DelegatingSecurityContextExecutor;
import org.springframework.security.task.DelegatingSecurityContextAsyncTaskExecutor;

import java.util.concurrent.Executor;

/**
 * Configuration de la propagation du SecurityContext (et donc du jeton JWT)
 * dans les appels asynchrones (@Async et Executor).
 * Sans DelegatingSecurityContextAsyncTaskExecutor, SecurityContextHolder est vide
 * dans les threads enfants car il utilise un ThreadLocal par defaut.
 */
@Configuration
@EnableAsync
public class AsyncConfig {

    @Bean(name = "taskExecutor")
    public Executor taskExecutor() {
        ThreadPoolTaskExecutor delegate = new ThreadPoolTaskExecutor();
        delegate.setCorePoolSize(4);
        delegate.setMaxPoolSize(10);
        delegate.setQueueCapacity(100);
        delegate.setThreadNamePrefix("order-async-");
        delegate.initialize();
        return new DelegatingSecurityContextAsyncTaskExecutor(delegate);
    }

    @Bean(name = "securityContextExecutor")
    public Executor securityContextExecutor() {
        ThreadPoolTaskExecutor delegate = new ThreadPoolTaskExecutor();
        delegate.setCorePoolSize(2);
        delegate.setMaxPoolSize(8);
        delegate.setQueueCapacity(50);
        delegate.setThreadNamePrefix("order-sec-async-");
        delegate.initialize();
        return new DelegatingSecurityContextExecutor(delegate);
    }
}
