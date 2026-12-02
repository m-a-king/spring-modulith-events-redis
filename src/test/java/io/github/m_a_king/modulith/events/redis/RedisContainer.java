package io.github.m_a_king.modulith.events.redis;

import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;

final class RedisContainer {

	static final GenericContainer<?> REDIS = new GenericContainer<>("redis:8.10-alpine").withExposedPorts(6379);

	static {
		REDIS.start();
	}

	private RedisContainer() {
	}

	static LettuceConnectionFactory connectionFactory() {
		var factory = new LettuceConnectionFactory(
				new RedisStandaloneConfiguration(REDIS.getHost(), REDIS.getMappedPort(6379)));
		factory.afterPropertiesSet();
		factory.start();
		return factory;
	}

	static StringRedisTemplate template(LettuceConnectionFactory factory) {
		var template = new StringRedisTemplate(factory);
		template.afterPropertiesSet();
		return template;
	}
}
