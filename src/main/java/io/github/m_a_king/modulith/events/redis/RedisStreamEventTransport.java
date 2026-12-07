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

import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.connection.stream.StreamRecords;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.modulith.events.RoutingTarget;
import org.springframework.modulith.events.support.EventExternalizationTransport;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/**
 * Appends each externalized event to the stream named by its routing target, one stream entry field per top-level
 * property of the event.
 * <p>
 * Strings, numbers and booleans are written as their text; binary data as Base64; nested objects and arrays as JSON;
 * {@code null} properties are left out because a stream entry cannot hold them. A stream entry has no key either, so
 * the key of a routing target is ignored.
 */
public class RedisStreamEventTransport implements EventExternalizationTransport {

	private static final Logger log = LoggerFactory.getLogger(RedisStreamEventTransport.class);

	private static final TypeReference<Map<String, Object>> PROPERTIES = new TypeReference<>() {};

	private final StringRedisTemplate redis;
	private final ObjectMapper mapper;
	private final Set<Class<?>> warnedAbout = ConcurrentHashMap.newKeySet();

	public RedisStreamEventTransport(StringRedisTemplate redis, ObjectMapper mapper) {
		this.redis = redis;
		this.mapper = mapper;
	}

	@Override
	public CompletableFuture<?> externalize(Object payload, RoutingTarget target) {
		// By event type, and without the key: it is resolved from the event by now, so it differs from event to event.
		if (target.getKey() != null && warnedAbout.add(payload.getClass())) {
			log.warn("Ignoring the routing key of {}: a stream entry has none", payload.getClass().getName());
		}
		// The target is resolved as well. Evaluating it again would run event data as an expression.
		var id = redis.opsForStream().add(StreamRecords.newRecord().in(target.getTarget()).ofMap(fieldsOf(payload)));
		return CompletableFuture.completedFuture(id);
	}

	Map<String, String> fieldsOf(Object payload) {
		var fields = new LinkedHashMap<String, String>();
		propertiesOf(payload).forEach((name, value) -> {
			if (value != null) {
				fields.put(name, textOf(value));
			}
		});
		if (fields.isEmpty()) {
			throw new IllegalArgumentException("A stream entry needs at least one non-null field: " + payload);
		}
		return fields;
	}

	private Map<String, Object> propertiesOf(Object payload) {
		try {
			return mapper.convertValue(payload, PROPERTIES);
		}
		catch (RuntimeException e) {
			throw new IllegalArgumentException("Only an event with properties can become a stream entry, not a "
					+ payload.getClass().getName(), e);
		}
	}

	private String textOf(Object value) {
		if (value instanceof byte[] bytes) {
			return Base64.getEncoder().encodeToString(bytes);
		}
		return isScalar(value) ? value.toString() : mapper.writeValueAsString(value);
	}

	private static boolean isScalar(Object value) {
		return value instanceof CharSequence || value instanceof Number || value instanceof Boolean;
	}
}
