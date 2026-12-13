package com.seriouschoi.aircheck.config

import com.fasterxml.jackson.core.JsonGenerator
import com.fasterxml.jackson.core.JsonParser
import com.fasterxml.jackson.databind.DeserializationContext
import com.fasterxml.jackson.databind.JsonDeserializer
import com.fasterxml.jackson.databind.JsonSerializer
import com.fasterxml.jackson.databind.SerializerProvider
import org.springframework.boot.jackson.JsonComponent
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * 시각 JSON 형식을 코드로 고정한다. 쓰기(직렬화)와 읽기(역직렬화)를 짝으로 둔다.
 *
 * Spring Boot/Jackson 기본 설정(WRITE_DATES_AS_TIMESTAMPS 등)이 바뀌어도 형식이 달라지지 않도록
 * 기본 시각 모듈에 기대지 않고 직접 정의한다. Spring ObjectMapper 전체에 적용된다.
 * API 응답(쓰기)과 Redis 캐시(쓰기·읽기, RedisJsonCache)가 같은 형식을 쓴다.
 * 형식이 다른 문자열은 대체값 없이 예외로 실패한다.
 * (@JsonComponent는 Spring Boot가 ObjectMapper에 자동 등록한다)
 */

/** Instant → ISO 8601 UTC 문자열. 예: "2026-03-20T00:00:00Z" */
@JsonComponent
class InstantJsonSerializer : JsonSerializer<Instant>() {
    override fun serialize(value: Instant, gen: JsonGenerator, serializers: SerializerProvider) {
        gen.writeString(DateTimeFormatter.ISO_INSTANT.format(value))
    }
}

/** LocalDate → ISO 8601 날짜 문자열. 예: "2026-03-20" */
@JsonComponent
class LocalDateJsonSerializer : JsonSerializer<LocalDate>() {
    override fun serialize(value: LocalDate, gen: JsonGenerator, serializers: SerializerProvider) {
        gen.writeString(DateTimeFormatter.ISO_LOCAL_DATE.format(value))
    }
}

/** ISO 8601 UTC 문자열 → Instant. 예: "2026-03-20T00:00:00Z" */
@JsonComponent
class InstantJsonDeserializer : JsonDeserializer<Instant>() {
    override fun deserialize(p: JsonParser, ctxt: DeserializationContext): Instant =
        Instant.parse(p.valueAsString)
}

/** ISO 8601 날짜 문자열 → LocalDate. 예: "2026-03-20" */
@JsonComponent
class LocalDateJsonDeserializer : JsonDeserializer<LocalDate>() {
    override fun deserialize(p: JsonParser, ctxt: DeserializationContext): LocalDate =
        LocalDate.parse(p.valueAsString, DateTimeFormatter.ISO_LOCAL_DATE)
}
