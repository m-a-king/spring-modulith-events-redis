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
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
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

	record Attachment(byte[] content) {
	}

	@Test
	void writesEachTopLevelPropertyAsAStreamField() {
		var factory = RedisContainer.connectionFactory();
		var redis = RedisContainer.template(factory);
		var transport = new RedisStreamEventTransport(redis, JsonMapper.builder().build());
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
	@ExtendWith(OutputCaptureExtension.class)
	void warnsOncePerEventTypeThatTheRoutingKeyIsIgnored(CapturedOutput output) {
		var factory = RedisContainer.connectionFactory();
		var redis = RedisContainer.template(factory);
		var transport = new RedisStreamEventTransport(redis, JsonMapper.builder().build());
		var stream = "orders-" + UUID.randomUUID();

		transport.externalize(new OrderPlaced(7, "kim", true, List.of(), null),
				RoutingTarget.forTarget(stream).andKey("kim")).join();
		transport.externalize(new OrderPlaced(8, "lee", true, List.of(), null),
				RoutingTarget.forTarget(stream).andKey("lee")).join();

		assertThat(redis.opsForStream().size(stream)).isEqualTo(2);
		assertThat(output.getOut().split("Ignoring the routing key", -1)).hasSize(2);
		assertThat(output).doesNotContain("kim").doesNotContain("lee");
		factory.destroy();
	}

	@Test
	void writesToTheStreamAsNamedWithoutEvaluatingItAsAnExpression() {
		var factory = RedisContainer.connectionFactory();
		var redis = RedisContainer.template(factory);
		var transport = new RedisStreamEventTransport(redis, JsonMapper.builder().build());
		var stream = "#{T(java.lang.System).setProperty('" + UUID.randomUUID() + "', 'evaluated')}";

		transport.externalize(new Nothing("value"), RoutingTarget.forTarget(stream).withoutKey()).join();

		assertThat(redis.opsForStream().size(stream)).isEqualTo(1);
		redis.delete(stream);
		factory.destroy();
	}

	@Test
	void writesBinaryDataAsBase64WithoutQuotes() {
		var factory = RedisContainer.connectionFactory();
		var transport = new RedisStreamEventTransport(RedisContainer.template(factory), JsonMapper.builder().build());

		assertThat(transport.fieldsOf(new Attachment(new byte[] { 1, 2, 3 }))).containsEntry("content", "AQID");
		factory.destroy();
	}

	@Test
	void rejectsAnEventThatIsNotAnObjectNamingItsType() {
		var factory = RedisContainer.connectionFactory();
		var transport = new RedisStreamEventTransport(RedisContainer.template(factory), JsonMapper.builder().build());

		assertThatIllegalArgumentException().isThrownBy(() -> transport.fieldsOf("just text"))
				.withMessageContaining("java.lang.String");
		factory.destroy();
	}

	@Test
	void rejectsAnEventWithoutAnyNonNullProperty() {
		var factory = RedisContainer.connectionFactory();
		var transport = new RedisStreamEventTransport(RedisContainer.template(factory), JsonMapper.builder().build());

		assertThatIllegalArgumentException().isThrownBy(
				() -> transport.externalize(new Nothing(null), RoutingTarget.forTarget("nothing").withoutKey()));
		factory.destroy();
	}
}
