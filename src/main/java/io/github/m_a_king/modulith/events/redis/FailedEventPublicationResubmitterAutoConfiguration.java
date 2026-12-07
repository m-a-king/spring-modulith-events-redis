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

import java.util.Objects;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.modulith.events.FailedEventPublications;

/**
 * Resubmits failed event publications when an interval is set.
 */
@AutoConfiguration(afterName = "org.springframework.modulith.events.config.EventPublicationAutoConfiguration")
@EnableConfigurationProperties(RedisEventsProperties.class)
public class FailedEventPublicationResubmitterAutoConfiguration {

	@Bean
	@ConditionalOnBean(FailedEventPublications.class)
	@ConditionalOnMissingBean
	@ConditionalOnProperty("modulith.events.redis.resubmit-interval")
	FailedEventPublicationResubmitter failedEventPublicationResubmitter(FailedEventPublications publications,
			RedisEventsProperties properties) {
		return new FailedEventPublicationResubmitter(publications, Objects.requireNonNull(properties.resubmitInterval(),
				"modulith.events.redis.resubmit-interval must be a duration, for example 30s"));
	}
}
