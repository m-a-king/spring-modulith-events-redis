# spring-modulith-events-redis

Externalizes [Spring Modulith](https://docs.spring.io/spring-modulith/reference/events.html#externalization) events to Redis Streams, the way `spring-modulith-events-kafka` does for Kafka.

This library only sends. To consume streams, see [spring-redis-streams](https://github.com/m-a-king/spring-redis-streams). Neither needs the other.

> Early version. The API can still change, and it is not on Maven Central yet.

## Installation

Available from [JitPack](https://jitpack.io/#m-a-king/spring-modulith-events-redis):

```kotlin
repositories {
    maven("https://jitpack.io") {
        content { includeGroup("com.github.m-a-king") }
    }
}

dependencies {
    implementation("com.github.m-a-king:spring-modulith-events-redis:v0.1.0")
}
```

## Usage

Annotate an event with the stream it goes to and publish it in a transaction. After the commit it is appended to the stream with `XADD`.

```java
@Externalized("orders")
record OrderPlaced(long orderId, String customer) {}
```

Your application needs Spring Data Redis and a Spring Modulith event publication registry, for example `spring-modulith-starter-jdbc`. The library configures itself.

Each top-level property becomes one field of the stream entry:

| Property value | Field value |
|---|---|
| String, number, boolean, enum | its text |
| Nested object or collection | JSON |
| `null` | no field |

## Resending failed events

Spring Modulith keeps events that could not be sent, but only sends them again when asked to. Set an interval to do that periodically:

```properties
modulith.events.redis.resubmit-interval=30s
```

This resubmits every failed publication in the registry, not only the ones sent to Redis. An event can be appended more than once, so consumers must tolerate duplicates.

## Compatibility

Java 17 or later. Tested with Spring Boot 4.2 and Spring Modulith 2.2, and with Spring Boot 4.1 and Spring Modulith 2.1. Only the `module-listener` externalization mode is supported.

## License

[Apache License 2.0](LICENSE)
