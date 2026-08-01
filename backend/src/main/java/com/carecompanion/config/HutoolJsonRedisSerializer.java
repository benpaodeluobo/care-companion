package com.carecompanion.config;

import cn.hutool.json.JSONUtil;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.data.redis.serializer.SerializationException;

import java.nio.charset.StandardCharsets;

public class HutoolJsonRedisSerializer implements RedisSerializer<Object> {

    @Override
    public byte[] serialize(Object obj) throws SerializationException {
        if (obj == null) {
            return new byte[0];
        }
        String className = obj.getClass().getName();
        String json = JSONUtil.toJsonStr(obj);
        String combined = className + "\n" + json;
        return combined.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public Object deserialize(byte[] bytes) throws SerializationException {
        if (bytes == null || bytes.length == 0) {
            return null;
        }
        String str = new String(bytes, StandardCharsets.UTF_8);
        int sep = str.indexOf('\n');
        if (sep < 0) {
            return JSONUtil.parse(str);
        }
        String className = str.substring(0, sep);
        String json = str.substring(sep + 1);
        try {
            Class<?> clazz = Class.forName(className);
            return JSONUtil.toBean(json, clazz);
        } catch (ClassNotFoundException e) {
            return JSONUtil.parse(json);
        }
    }
}