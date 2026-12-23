package com.krikbuzz.krikbuzz_live.ai.commentary.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;


@Configuration
@EnableAsync
public class CommentaryAsyncConfig {

    private static final Logger log =
            LoggerFactory.getLogger(CommentaryAsyncConfig.class);

    @Bean(name = "commentaryTaskExecutor")
    public ThreadPoolTaskExecutor commentaryTaskExecutor() {

        ThreadPoolTaskExecutor executor =
                new ThreadPoolTaskExecutor();

        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(200);
        executor.setThreadNamePrefix("commentary-");

        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(10);

        // Commentary is non-critical. Never execute rejected AI work
        // on the event-publishing thread.
        executor.setRejectedExecutionHandler(
                (task, threadPoolExecutor) ->
                        log.warn(
                                "Commentary task rejected. Active threads: {}, queued tasks: {}",
                                threadPoolExecutor.getActiveCount(),
                                threadPoolExecutor.getQueue().size()
                        )
        );

        executor.initialize();

        return executor;
    }
}