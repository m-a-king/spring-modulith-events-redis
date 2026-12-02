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
		return new FailedEventPublicationResubmitter(publications, Objects.requireNonNull(properties.resubmitInterval()));
	}
}
