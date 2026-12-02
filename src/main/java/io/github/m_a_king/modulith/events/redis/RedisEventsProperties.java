package io.github.m_a_king.modulith.events.redis;

import java.time.Duration;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param resubmitInterval how often failed event publications are resubmitted; no resubmission when unset. This
 * resubmits every failed publication of the registry, not only the ones sent to Redis.
 */
@ConfigurationProperties("modulith.events.redis")
public record RedisEventsProperties(@Nullable Duration resubmitInterval) {
}
