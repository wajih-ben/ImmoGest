package com.immogest.web.messaging;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;

import java.io.IOException;
import java.time.LocalDateTime;

/**
 * Shared JSON serializer/parser for messaging DTOs without extra Jackson modules.
 */
public final class MessagingJson {

    private static final ObjectMapper MAPPER = createMapper();

    private MessagingJson() {
    }

    private static ObjectMapper createMapper() {
        ObjectMapper mapper = new ObjectMapper();
        SimpleModule timeModule = new SimpleModule();
        timeModule.addSerializer(LocalDateTime.class, new JsonSerializer<>() {
            @Override
            public void serialize(LocalDateTime value, JsonGenerator gen, SerializerProvider serializers)
                    throws IOException {
                gen.writeString(value == null ? null : value.toString());
            }
        });
        mapper.registerModule(timeModule);
        return mapper;
    }

    public static String stringify(Object value) throws IOException {
        return MAPPER.writeValueAsString(value);
    }

    public static JsonNode parse(String json) throws IOException {
        return MAPPER.readTree(json);
    }
}
