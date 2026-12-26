package dev.enterpriseflow.core.validation;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Small typed accessor over a rule's JSON params, e.g. {"maxAmount":1000000}. */
public final class JsonParams {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private final Map<String, Object> values;

    private JsonParams(Map<String, Object> values) {
        this.values = values;
    }

    public static JsonParams parse(String json) {
        if (json == null || json.isBlank()) {
            return new JsonParams(Map.of());
        }
        try {
            return new JsonParams(MAPPER.readValue(json, new TypeReference<Map<String, Object>>() { }));
        } catch (Exception e) {
            throw new IllegalArgumentException("Rule params are not valid JSON object: " + json, e);
        }
    }

    public static JsonParams of(Map<String, Object> values) {
        return new JsonParams(values == null ? Map.of() : values);
    }

    public String string(String key, String fallback) {
        Object v = values.get(key);
        return v == null ? fallback : v.toString();
    }

    public BigDecimal decimal(String key, BigDecimal fallback) {
        Object v = values.get(key);
        return v == null ? fallback : new BigDecimal(v.toString());
    }

    public int integer(String key, int fallback) {
        Object v = values.get(key);
        return v == null ? fallback : new BigDecimal(v.toString()).intValue();
    }

    public boolean bool(String key, boolean fallback) {
        Object v = values.get(key);
        return v == null ? fallback : Boolean.parseBoolean(v.toString());
    }

    public List<String> strings(String key) {
        Object v = values.get(key);
        if (v instanceof List<?> list) {
            return list.stream().map(String::valueOf).toList();
        }
        return List.of();
    }
}
