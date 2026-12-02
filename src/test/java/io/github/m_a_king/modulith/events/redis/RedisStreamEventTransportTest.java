package io.github.m_a_king.modulith.events.redis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.data.domain.Range;
import org.springframework.modulith.events.RoutingTarget;

import tools.jackson.databind.json.JsonMapper;

class RedisStreamEventTransportTest {

	record Item(String sku, int quantity) {
	}

	record OrderPlaced(long orderId, String customer, boolean gift, List<Item> items, String note) {
	}

	record Nothing(String value) {
	}

	@Test
	void writesEachTopLevelPropertyAsAStreamField() {
		var factory = RedisContainer.connectionFactory();
		var redis = RedisContainer.template(factory);
		var transport = new RedisStreamEventTransport(redis, JsonMapper.builder().build(), new DefaultListableBeanFactory());
		var stream = "orders-" + UUID.randomUUID();

		transport.externalize(new OrderPlaced(7, "kim", true, List.of(new Item("A-1", 2)), null),
				RoutingTarget.forTarget(stream).withoutKey()).join();

		var entries = redis.<String, String> opsForStream().range(stream, Range.unbounded());
		assertThat(entries).singleElement().satisfies(entry -> assertThat(entry.getValue())
				.containsEntry("orderId", "7")
				.containsEntry("customer", "kim")
				.containsEntry("gift", "true")
				.containsEntry("items", "[{\"sku\":\"A-1\",\"quantity\":2}]")
				.doesNotContainKey("note"));
		factory.destroy();
	}

	@Test
	void rejectsAnEventWithoutAnyNonNullProperty() {
		var factory = RedisContainer.connectionFactory();
		var transport = new RedisStreamEventTransport(RedisContainer.template(factory), JsonMapper.builder().build(),
				new DefaultListableBeanFactory());

		assertThatIllegalArgumentException().isThrownBy(
				() -> transport.externalize(new Nothing(null), RoutingTarget.forTarget("nothing").withoutKey()));
		factory.destroy();
	}
}
