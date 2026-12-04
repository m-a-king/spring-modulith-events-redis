/*
 * Copyright 2026 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.github.m_a_king.modulith.events.redis;

import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.modulith.events.FailedEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.scheduling.concurrent.CustomizableThreadFactory;

/**
 * Resubmits failed event publications on a fixed delay.
 * <p>
 * Spring Modulith keeps a publication whose externalization failed, but sends it again only when asked to. Without
 * this, an event whose stream write failed while Redis was briefly unreachable stays unsent until the next restart.
 */
public class FailedEventPublicationResubmitter implements SmartLifecycle {

	private static final Logger log = LoggerFactory.getLogger(FailedEventPublicationResubmitter.class);

	private final FailedEventPublications publications;
	private final Duration interval;
	private volatile @Nullable ScheduledExecutorService schedule;

	public FailedEventPublicationResubmitter(FailedEventPublications publications, Duration interval) {
		this.publications = publications;
		this.interval = interval;
	}

	@Override
	public void start() {
		var started = Executors.newSingleThreadScheduledExecutor(new CustomizableThreadFactory("event-publication-resubmit-"));
		var millis = interval.toMillis();
		started.scheduleWithFixedDelay(this::resubmit, millis, millis, TimeUnit.MILLISECONDS);
		schedule = started;
	}

	@Override
	public void stop() {
		var running = schedule;
		if (running != null) {
			running.shutdownNow();
		}
		schedule = null;
	}

	@Override
	public boolean isRunning() {
		return schedule != null;
	}

	// An exception would cancel the fixed-delay task for good.
	private void resubmit() {
		try {
			publications.resubmit(ResubmissionOptions.defaults());
		}
		catch (RuntimeException e) {
			log.warn("Could not resubmit failed event publications: {}", e.getMessage());
		}
	}
}
