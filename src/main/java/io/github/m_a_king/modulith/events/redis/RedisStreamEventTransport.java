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

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import org.springframework.beans.factory.BeanFactory;
import org.springframework.context.expression.BeanFactoryResolver;
import org.springframework.data.redis.connection.stream.StreamRecords;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.modulith.events.RoutingTarget;
import org.springframework.modulith.events.support.BrokerRouting;
import org.springframework.modulith.events.support.EventExternalizationTransport;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/**
 * Appends each externalized event to the stream named by its routing target, one stream entry field per top-level
 * property of the event.
 * <p>
 * Strings, numbers and booleans are written as their text; nested objects and arrays as JSON; {@code null} properties
 * are left out because a stream entry cannot hold them.
 */
public class RedisStreamEventTransport implements EventExternalizationTransport {

	private static final TypeReference<Map<String, Object>> PROPERTIES = new TypeReference<>() {};

	private final StringRedisTemplate redis;
	private final ObjectMapper mapper;
	private final StandardEvaluationContext context;

	public RedisStreamEventTransport(StringRedisTemplate redis, ObjectMapper mapper, BeanFactory beanFactory) {
		this.redis = redis;
		this.mapper = mapper;
		this.context = new StandardEvaluationContext();
		this.context.setBeanResolver(new BeanFactoryResolver(beanFactory));
	}

	@Override
	public CompletableFuture<?> externalize(Object payload, RoutingTarget target) {
		var stream = BrokerRouting.of(target, context).getTarget(payload);
		var id = redis.opsForStream().add(StreamRecords.newRecord().in(stream).ofMap(fieldsOf(payload)));
		return CompletableFuture.completedFuture(id);
	}

	Map<String, String> fieldsOf(Object payload) {
		var fields = new LinkedHashMap<String, String>();
		mapper.convertValue(payload, PROPERTIES).forEach((name, value) -> {
			if (value == null) {
				return;
			}
			fields.put(name, isScalar(value) ? value.toString() : mapper.writeValueAsString(value));
		});
		if (fields.isEmpty()) {
			throw new IllegalArgumentException("A stream entry needs at least one non-null field: " + payload);
		}
		return fields;
	}

	private static boolean isScalar(Object value) {
		return value instanceof CharSequence || value instanceof Number || value instanceof Boolean;
	}
}
