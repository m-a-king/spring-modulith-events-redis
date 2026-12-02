package io.github.m_a_king.modulith.events.redis;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.data.redis.autoconfigure.DataRedisAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.modulith.events.EventExternalizationConfiguration;
import org.springframework.modulith.events.support.EventExternalizerModuleListener;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

class RedisStreamsAutoConfigurationTest {

	private final ApplicationContextRunner runner = new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(DataRedisAutoConfiguration.class,
					RedisStreamEventExternalizerAutoConfiguration.class, RedisStreamConsumerAutoConfiguration.class))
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
	void startsConsumersOnlyWhenASubscriptionIsDeclared() {
		runner.run(context -> assertThat(context).doesNotHaveBean(RedisStreamConsumers.class));
		runner.withBean(RedisStreamSubscription.class,
				() -> new RedisStreamSubscription("s-" + UUID.randomUUID(), "g", "c1", entry -> {}))
				.run(context -> assertThat(context).hasSingleBean(RedisStreamConsumers.class));
	}

	@Test
	void backsOffWhenTheApplicationAlreadyRegisteredTheExternalizer() {
		runner.withBean("redisStreamEventExternalizer", EventExternalizerModuleListener.class,
				() -> new EventExternalizerModuleListener(EventExternalizationConfiguration.disabled(),
						(payload, target) -> CompletableFuture.completedFuture(null)))
				.run(context -> assertThat(context).hasSingleBean(EventExternalizerModuleListener.class));
	}
}
