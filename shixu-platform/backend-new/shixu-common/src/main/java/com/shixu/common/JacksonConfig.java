package com.shixu.common;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 时间字段统一：
 *  - 输出 yyyy-MM-dd HH:mm:ss（东八区）
 *  - 输入宽松解析：yyyy-MM-dd HH:mm[:ss]、yyyy-MM-dd'T'HH:mm[:ss[.SSS]]、带时区的 ISO 格式、毫秒时间戳
 */
@Configuration
public class JacksonConfig {

    @Bean
    public Jackson2ObjectMapperBuilderCustomizer shixuJacksonCustomizer() {
        return builder -> {
            builder.serializers(new LocalDateTimeSerializer(DateTimeUtil.FMT));
            builder.deserializers(new LenientLocalDateTimeDeserializer());
        };
    }

    public static class LenientLocalDateTimeDeserializer extends JsonDeserializer<LocalDateTime> {

        private static final DateTimeFormatter[] FORMATS = {
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
                DateTimeFormatter.ISO_LOCAL_DATE_TIME
        };

        @Override
        public Class<?> handledType() {
            return LocalDateTime.class;
        }

        @Override
        public LocalDateTime deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
            if (p.hasToken(JsonToken.VALUE_NUMBER_INT)) {
                return LocalDateTime.ofInstant(Instant.ofEpochMilli(p.getLongValue()), DateTimeUtil.ZONE);
            }
            String text = p.getText();
            if (text == null) {
                return null;
            }
            text = text.trim();
            if (text.isEmpty()) {
                return null;
            }
            for (DateTimeFormatter f : FORMATS) {
                try {
                    return LocalDateTime.parse(text, f);
                } catch (DateTimeParseException ignored) {
                    // 继续尝试下一种格式
                }
            }
            try {
                return OffsetDateTime.parse(text).atZoneSameInstant(DateTimeUtil.ZONE).toLocalDateTime();
            } catch (DateTimeParseException e) {
                throw InvalidFormatException.from(p, "时间格式不正确，应为 yyyy-MM-dd HH:mm[:ss]", text,
                        LocalDateTime.class);
            }
        }
    }
}
