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

import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.modulith.events.EventExternalizationConfiguration;
import org.springframework.modulith.events.ExternalizationMode;
import org.springframework.modulith.events.support.EventExternalizerModuleListener;

import tools.jackson.databind.json.JsonMapper;

/**
 * Registers the Redis Streams transport with Spring Modulith's module-listener externalization mode.
 */
@AutoConfiguration(afterName = {
		"org.springframework.modulith.events.config.EventExternalizationAutoConfiguration",
		"org.springframework.boot.data.redis.autoconfigure.DataRedisAutoConfiguration",
		"org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration" })
@ConditionalOnClass({ StringRedisTemplate.class, EventExternalizerModuleListener.class })
@ConditionalOnProperty(name = "spring.modulith.events.externalization.enabled", havingValue = "true",
		matchIfMissing = true)
public class RedisStreamEventExternalizerAutoConfiguration {

	// Backs off by name only: a type check would also back off for another broker's externalizer. A missing
	// StringRedisTemplate is not a reason to back off: events would silently go nowhere.
	@Bean
	@ConditionalOnBean(EventExternalizationConfiguration.class)
	@ConditionalOnMissingBean(name = "redisStreamEventExternalizer")
	@ConditionalOnProperty(name = ExternalizationMode.PROPERTY, havingValue = "module-listener", matchIfMissing = true)
	EventExternalizerModuleListener redisStreamEventExternalizer(EventExternalizationConfiguration configuration,
			StringRedisTemplate redis, ObjectProvider<JsonMapper> mapper, BeanFactory beanFactory) {
		var transport = new RedisStreamEventTransport(redis, mapper.getIfUnique(() -> JsonMapper.builder().build()));
		return new EventExternalizerModuleListener(configuration, transport, beanFactory);
	}
}
