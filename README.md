# spring-modulith-events-redis

Externalizes [Spring Modulith](https://docs.spring.io/spring-modulith/reference/events.html#externalization) events to Redis Streams, the way `spring-modulith-events-kafka` does for Kafka.

This library only sends. To consume streams, see [spring-redis-streams](https://github.com/m-a-king/spring-redis-streams). Neither needs the other.

## Installation

Available from Maven Central:

```kotlin
dependencies {
    implementation("io.github.m-a-king:spring-modulith-events-redis:1.0.0")
}
```

```xml
<dependency>
    <groupId>io.github.m-a-king</groupId>
    <artifactId>spring-modulith-events-redis</artifactId>
    <version>1.0.0</version>
</dependency>
```

## Usage

Annotate an event with the stream it goes to and publish it in a transaction. After the commit it is appended to the stream with `XADD`.

```java
@Externalized("orders")
record OrderPlaced(long orderId, String customer) {}
```

Your application needs Spring Data Redis and a Spring Modulith event publication registry, for example `spring-modulith-starter-jdbc`. The library configures itself and writes through the application's `StringRedisTemplate`; with several of them, mark one as primary.

Each top-level property becomes one field of the stream entry:

| Property value | Field value |
|---|---|
| String, number, boolean, enum | its text |
| Date, time, duration, UUID | its text as Jackson writes it, for example `2026-01-02T03:04:05Z` |
| Binary data (`byte[]`) | Base64 |
| Nested object or collection | JSON |
| `null` | no field |

Properties are read with the application's `JsonMapper`, so its naming strategy and date format decide the field names and values.

What cannot be sent:

- **An event without any non-null property**, such as `record CacheCleared() {}`. A stream entry needs at least one field.
- **An event that is not an object**, such as a `String` or a `List`.

Both fail when the event is sent and are kept as failed publications.

A stream entry has no key and no headers. The part after `::` in `@Externalized("orders::#{...}")` and headers set through `EventExternalizationConfiguration` are ignored. An ignored key is logged as a warning, once per event type.

## Resending failed events

Spring Modulith keeps events that could not be sent, but only sends them again when asked to. Set an interval to do that periodically:

```properties
modulith.events.redis.resubmit-interval=30s
```

This resubmits failed publications of the whole registry, not only the ones sent to Redis. An event can be appended more than once, so consumers must tolerate duplicates.

Every run takes the 100 oldest failed publications. Ones that can never succeed stay among them, so 100 of those hold up everything newer. With Spring Modulith 2.2 set `spring.modulith.events.resubmission.abandon-after-attempts` to drop them after a number of attempts; Spring Modulith 2.1 never gives up on a publication.

Only publications marked as failed are resubmitted. One left in progress by an instance that died is picked up once `spring.modulith.events.staleness` marks it as failed. The JDBC registry finds failed publications only with its current schema, not with `spring.modulith.events.jdbc.use-legacy-structure`.

## Compatibility

Java 17 or later. Tested with Spring Boot 4.2 and Spring Modulith 2.2, and with Spring Boot 4.1 and Spring Modulith 2.1.2. Spring Modulith 2.1.2 is the oldest version that works. Only the `module-listener` externalization mode is supported.

## License

[Apache License 2.0](LICENSE)
