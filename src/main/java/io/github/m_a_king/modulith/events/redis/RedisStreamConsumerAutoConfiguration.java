package io.github.m_a_king.modulith.events.redis;

import java.util.List;
import java.util.Objects;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.stream.StreamMessageListenerContainer;
import org.springframework.modulith.events.FailedEventPublications;

/**
 * Starts consumers for {@link RedisStreamSubscription} beans and, when an interval is set, resubmits failed event
 * publications.
 */
@AutoConfiguration(afterName = { "org.springframework.boot.data.redis.autoconfigure.DataRedisAutoConfiguration",
		"org.springframework.modulith.events.config.EventPublicationAutoConfiguration" })
@ConditionalOnClass(StreamMessageListenerContainer.class)
@EnableConfigurationProperties(RedisStreamsProperties.class)
public class RedisStreamConsumerAutoConfiguration {

	@Bean
	@ConditionalOnBean({ RedisConnectionFactory.class, StringRedisTemplate.class, RedisStreamSubscription.class })
	@ConditionalOnMissingBean
	RedisStreamConsumers redisStreamConsumers(RedisConnectionFactory connectionFactory, StringRedisTemplate redis,
			List<RedisStreamSubscription> subscriptions, RedisStreamsProperties properties) {
		return new RedisStreamConsumers(connectionFactory, redis, subscriptions, properties);
	}

	@Bean
	@ConditionalOnBean(FailedEventPublications.class)
	@ConditionalOnMissingBean
	@ConditionalOnProperty("modulith.events.redis.resubmit-interval")
	FailedEventPublicationResubmitter failedEventPublicationResubmitter(FailedEventPublications publications,
			RedisStreamsProperties properties) {
		return new FailedEventPublicationResubmitter(publications, Objects.requireNonNull(properties.resubmitInterval()));
	}
}
