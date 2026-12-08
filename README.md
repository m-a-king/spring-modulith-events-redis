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

Your application needs Spring Data Redis and a Spring Modulith event publication registry, for example `spring-modulith-starter-jdbc`. What changed between versions is in the [releases](https://github.com/m-a-king/spring-modulith-events-redis/releases).

## Usage

Annotate an event with the stream it goes to and publish it in a transaction. After the commit it is appended to the stream with `XADD`.

```java
@Externalized("orders")
record OrderPlaced(long orderId, String customer) {}
```

Publishing `new OrderPlaced(42, "kim")` adds this entry:

```
> XRANGE orders - +
1) 1) "1767322800000-0"
   2) 1) "orderId"
      2) "42"
      3) "customer"
      4) "kim"
```

The library configures itself and writes through the application's `StringRedisTemplate`. With several of them, mark one as primary.

## Before you rely on it

1. **An event can be appended more than once.** Consumers must tolerate duplicates.
2. **Failed events are not sent again by default.** Spring Modulith keeps them, and [resending](#resending-failed-events) has to be switched on.
3. **A stream entry has no key and no headers.** A routing key and headers are ignored.
4. **Some events cannot be sent at all.** See [what cannot be sent](#what-cannot-be-sent).

## How an event becomes an entry

Each top-level property becomes one field of the stream entry:

| Property value | Field value |
|---|---|
| String, number, boolean, enum | its text |
| Date, time, duration, UUID | its text as Jackson writes it, for example `2026-01-02T03:04:05Z` |
| Binary data (`byte[]`) | Base64 |
| Nested object or collection | JSON |
| `null` | no field |

Properties are read with the application's `JsonMapper`, so its naming strategy and date format decide the field names and values.

### What cannot be sent

- **An event without any non-null property**, such as `record CacheCleared() {}`. A stream entry needs at least one field.
- **An event that is not an object**, such as a `String` or a `List`.

Both fail when the event is sent and are kept as failed publications.

### Keys and headers

A stream entry has neither. The part after `::` in `@Externalized("orders::#{...}")` and headers set through `EventExternalizationConfiguration` are ignored. An ignored key is logged as a warning, once per event type.

## Resending failed events

Spring Modulith keeps events that could not be sent, but only sends them again when asked to. Nothing is resent unless you set an interval:

```properties
modulith.events.redis.resubmit-interval=30s
```

- **The whole registry is resubmitted**, not only the publications sent to Redis.
- **Every run takes the 100 oldest failed publications.** Ones that can never succeed stay among them, so 100 of those hold up everything newer. With Spring Modulith 2.2 set `spring.modulith.events.resubmission.abandon-after-attempts` to drop them after a number of attempts. Spring Modulith 2.1 never gives up on a publication.
- **Only publications marked as failed are resubmitted.** One left in progress by an instance that died is picked up once `spring.modulith.events.staleness` marks it as failed.
- **The JDBC registry needs its current schema.** With `spring.modulith.events.jdbc.use-legacy-structure` failed publications are not found.

## Operating it

The library logs two warnings, with loggers under `io.github.m_a_king.modulith.events.redis`:

| Message starts with | Meaning |
|---|---|
| `Ignoring the routing key of` | An event type declares a key after `::`. Logged once per type |
| `Could not resubmit failed event publications` | A resubmission run failed, usually because the registry could not be read. The next run tries again |

A send that fails is not logged by this library. Spring Modulith records it as a failed publication, so the number of incomplete publications in the registry is what to watch.

## Compatibility

Java 17 or later. Tested with Spring Boot 4.2 and Spring Modulith 2.2, and with Spring Boot 4.1 and Spring Modulith 2.1.2. Spring Modulith 2.1.2 is the oldest version that works. Only the `module-listener` externalization mode is supported.

## License

[Apache License 2.0](LICENSE)
