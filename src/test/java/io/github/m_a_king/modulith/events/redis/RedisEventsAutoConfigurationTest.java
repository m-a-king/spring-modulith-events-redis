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

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.aop.AopAutoConfiguration;
import org.springframework.boot.data.redis.autoconfigure.DataRedisAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.modulith.events.EventExternalizationConfiguration;
import org.springframework.modulith.events.FailedEventPublications;
import org.springframework.modulith.events.config.EventPublicationAutoConfiguration;
import org.springframework.modulith.events.core.EventPublicationRepository;
import org.springframework.modulith.events.support.EventExternalizerModuleListener;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

class RedisEventsAutoConfigurationTest {

	private final ApplicationContextRunner runner = new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(DataRedisAutoConfiguration.class,
					RedisStreamEventExternalizerAutoConfiguration.class,
					FailedEventPublicationResubmitterAutoConfiguration.class))
			.withPropertyValues("spring.data.redis.host=" + RedisContainer.REDIS.getHost(),
					"spring.data.redis.port=" + RedisContainer.REDIS.getMappedPort(6379))
			.withBean(ObjectMapper.class, () -> JsonMapper.builder().build())
			.withBean(EventExternalizationConfiguration.class, EventExternalizationConfiguration::disabled);

	@Test
	void registersTheExternalizerInModuleListenerMode() {
		runner.run(context -> assertThat(context).hasSingleBean(EventExternalizerModuleListener.class));
	}

	@Test
	void leavesTheOutboxModeAlone() {
		runner.withPropertyValues("spring.modulith.events.externalization.mode=outbox")
				.run(context -> assertThat(context).doesNotHaveBean(EventExternalizerModuleListener.class));
	}

	@Test
	void backsOffWhenTheApplicationAlreadyRegisteredTheExternalizer() {
		runner.withBean("redisStreamEventExternalizer", EventExternalizerModuleListener.class,
				() -> new EventExternalizerModuleListener(EventExternalizationConfiguration.disabled(),
						(payload, target) -> CompletableFuture.completedFuture(null)))
				.run(context -> assertThat(context).hasSingleBean(EventExternalizerModuleListener.class));
	}

	// Uses Modulith's own auto-configuration: the registry it provides is created after this library's
	// configuration unless the ordering says otherwise.
	@Test
	void resubmitsOnlyWhenAnIntervalIsSet() {
		var withRegistry = runner
				.withConfiguration(AutoConfigurations.of(AopAutoConfiguration.class, EventPublicationAutoConfiguration.class))
				.withBean(EventPublicationRepository.class, RedisEventsAutoConfigurationTest::emptyRepository);

		withRegistry.run(context -> assertThat(context).hasSingleBean(FailedEventPublications.class)
				.doesNotHaveBean(FailedEventPublicationResubmitter.class));
		withRegistry.withPropertyValues("modulith.events.redis.resubmit-interval=30s")
				.run(context -> assertThat(context).hasSingleBean(FailedEventPublicationResubmitter.class));
	}

	private static EventPublicationRepository emptyRepository() {
		return (EventPublicationRepository) Proxy.newProxyInstance(EventPublicationRepository.class.getClassLoader(),
				new Class<?>[] { EventPublicationRepository.class }, (proxy, method, args) -> {
					var type = method.getReturnType();
					if (type == List.class) {
						return List.of();
					}
					if (type == Optional.class) {
						return Optional.empty();
					}
					if (type == Stream.class) {
						return Stream.empty();
					}
					if (type == boolean.class) {
						return false;
					}
					if (type == int.class || type == long.class) {
						return 0;
					}
					if (method.getName().equals("toString")) {
						return "emptyRepository";
					}
					return null;
				});
	}
}
