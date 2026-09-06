package com.scorm.elevate.config.asyncConfig;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

@Configuration
@EnableAsync
public class AsyncConfig {

		@Bean (name = "fileUploadExecutor")
		public Executor fileUploadExecutor() {
			ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
			executor.setCorePoolSize(4);
			executor.setMaxPoolSize(10);
			executor.setQueueCapacity(50);
			executor.setThreadNamePrefix("file-upload-");
			executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
			executor.initialize();
			return executor;
		}

		/**
		 * Runs queued background jobs.
		 *
		 * <p>Kept separate from the file-upload pool so a long package build cannot
		 * starve the uploads that in-flight requests are still waiting on. The pool
		 * is small on purpose: each job streams a large file to MinIO and parses it,
		 * and the queue -- not the pool -- is what absorbs a burst.
		 *
		 * <p>AbortPolicy rather than CallerRunsPolicy: the caller here is the queue
		 * poller, and blocking it would stop every other job from being claimed. The
		 * worker catches the rejection and fails that one job with a clear message.
		 */
		@Bean (name = "backgroundJobExecutor")
		public Executor backgroundJobExecutor() {
			ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
			executor.setCorePoolSize(2);
			executor.setMaxPoolSize(4);
			executor.setQueueCapacity(0);
			executor.setThreadNamePrefix("job-worker-");
			executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
			executor.setWaitForTasksToCompleteOnShutdown(true);
			executor.setAwaitTerminationSeconds(60);
			executor.initialize();
			return executor;
		}
}