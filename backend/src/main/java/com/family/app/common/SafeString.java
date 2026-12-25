package com.family.app.common;

import org.springframework.boot.jackson.JacksonComponent;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.deser.jdk.StringDeserializer;

/** PostgreSQL은 NUL 문자를 저장하지 못한다. 어느 칸으로 들어와도 500이 아니라 400이 되게 여기서 한 번에 막는다. */
@JacksonComponent
class SafeString extends StringDeserializer {

    @Override
    public String deserialize(JsonParser parser, DeserializationContext context) {
        String value = super.deserialize(parser, context);
        if (value != null && value.indexOf('\0') >= 0) {
            throw context.weirdStringException(value, String.class, "NUL 문자는 쓸 수 없다");
        }
        return value;
    }
}
