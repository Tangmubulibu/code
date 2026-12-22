package com.code.util;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 数据库类型 -> Java 类型 的映射
 */
public final class TypeMappingUtils {

    private TypeMappingUtils() {
    }

    /**
     * 内置默认映射，可在 application.yml 的 generator.type-mapping 中覆盖
     */
    private static final Map<String, String> DEFAULT_MAPPING = new LinkedHashMap<>();

    /**
     * 常见简单类型名对应的 import 包
     */
    private static final Map<String, String> SIMPLE_IMPORTS = new HashMap<>();

    static {
        // 整数
        DEFAULT_MAPPING.put("bigint", "Long");
        DEFAULT_MAPPING.put("int", "Integer");
        DEFAULT_MAPPING.put("integer", "Integer");
        DEFAULT_MAPPING.put("mediumint", "Integer");
        DEFAULT_MAPPING.put("smallint", "Integer");
        DEFAULT_MAPPING.put("tinyint", "Integer");
        DEFAULT_MAPPING.put("int2", "Integer");
        DEFAULT_MAPPING.put("int4", "Integer");
        DEFAULT_MAPPING.put("int8", "Long");
        DEFAULT_MAPPING.put("year", "Integer");
        DEFAULT_MAPPING.put("serial", "Integer");
        DEFAULT_MAPPING.put("bigserial", "Long");
        DEFAULT_MAPPING.put("smallserial", "Integer");
        // 布尔
        DEFAULT_MAPPING.put("bit", "Boolean");
        DEFAULT_MAPPING.put("bool", "Boolean");
        DEFAULT_MAPPING.put("boolean", "Boolean");
        // 浮点 / 小数
        DEFAULT_MAPPING.put("float", "Float");
        DEFAULT_MAPPING.put("float4", "Float");
        DEFAULT_MAPPING.put("double", "Double");
        DEFAULT_MAPPING.put("double precision", "Double");
        DEFAULT_MAPPING.put("float8", "Double");
        DEFAULT_MAPPING.put("real", "Double");
        DEFAULT_MAPPING.put("decimal", "BigDecimal");
        DEFAULT_MAPPING.put("numeric", "BigDecimal");
        DEFAULT_MAPPING.put("dec", "BigDecimal");
        DEFAULT_MAPPING.put("fixed", "BigDecimal");
        DEFAULT_MAPPING.put("money", "BigDecimal");
        DEFAULT_MAPPING.put("number", "BigDecimal");
        // 字符串
        DEFAULT_MAPPING.put("char", "String");
        DEFAULT_MAPPING.put("character", "String");
        DEFAULT_MAPPING.put("varchar", "String");
        DEFAULT_MAPPING.put("nvarchar", "String");
        DEFAULT_MAPPING.put("varchar2", "String");
        DEFAULT_MAPPING.put("nvarchar2", "String");
        DEFAULT_MAPPING.put("bpchar", "String");
        DEFAULT_MAPPING.put("tinytext", "String");
        DEFAULT_MAPPING.put("text", "String");
        DEFAULT_MAPPING.put("mediumtext", "String");
        DEFAULT_MAPPING.put("longtext", "String");
        DEFAULT_MAPPING.put("clob", "String");
        DEFAULT_MAPPING.put("nclob", "String");
        DEFAULT_MAPPING.put("enum", "String");
        DEFAULT_MAPPING.put("set", "String");
        DEFAULT_MAPPING.put("json", "String");
        DEFAULT_MAPPING.put("jsonb", "String");
        DEFAULT_MAPPING.put("uuid", "String");
        DEFAULT_MAPPING.put("citext", "String");
        DEFAULT_MAPPING.put("xml", "String");
        // 日期时间
        DEFAULT_MAPPING.put("date", "LocalDate");
        DEFAULT_MAPPING.put("time", "LocalTime");
        DEFAULT_MAPPING.put("datetime", "LocalDateTime");
        DEFAULT_MAPPING.put("timestamp", "LocalDateTime");
        DEFAULT_MAPPING.put("timestamptz", "OffsetDateTime");
        // 二进制
        DEFAULT_MAPPING.put("blob", "byte[]");
        DEFAULT_MAPPING.put("tinyblob", "byte[]");
        DEFAULT_MAPPING.put("mediumblob", "byte[]");
        DEFAULT_MAPPING.put("longblob", "byte[]");
        DEFAULT_MAPPING.put("binary", "byte[]");
        DEFAULT_MAPPING.put("varbinary", "byte[]");
        DEFAULT_MAPPING.put("bytea", "byte[]");

        SIMPLE_IMPORTS.put("BigDecimal", "java.math.BigDecimal");
        SIMPLE_IMPORTS.put("BigInteger", "java.math.BigInteger");
        SIMPLE_IMPORTS.put("LocalDate", "java.time.LocalDate");
        SIMPLE_IMPORTS.put("LocalTime", "java.time.LocalTime");
        SIMPLE_IMPORTS.put("LocalDateTime", "java.time.LocalDateTime");
        SIMPLE_IMPORTS.put("OffsetDateTime", "java.time.OffsetDateTime");
        SIMPLE_IMPORTS.put("ZonedDateTime", "java.time.ZonedDateTime");
        SIMPLE_IMPORTS.put("Instant", "java.time.Instant");
        SIMPLE_IMPORTS.put("Date", "java.util.Date");
        SIMPLE_IMPORTS.put("UUID", "java.util.UUID");
    }

    /**
     * 归一化数据库类型名：转小写、去掉长度参数与后续修饰
     */
    public static String normalizeDbType(String dbType) {
        if (dbType == null) {
            return "";
        }
        String s = dbType.trim().toLowerCase(Locale.ROOT);
        int paren = s.indexOf('(');
        if (paren >= 0) {
            s = s.substring(0, paren);
        }
        s = s.trim();
        // 多词类型先按完整形式匹配（如 double precision），否则取第一个单词（如 bigint unsigned）
        if (DEFAULT_MAPPING.containsKey(s)) {
            return s;
        }
        int space = s.indexOf(' ');
        if (space >= 0) {
            s = s.substring(0, space);
        }
        return s.trim();
    }

    /**
     * 解析 Java 类型（可能返回全限定名），优先级：配置覆盖 > 内置默认 > Object
     */
    public static String resolveJavaType(String dbType, Map<String, String> overrides) {
        String key = normalizeDbType(dbType);
        if (overrides != null) {
            for (Map.Entry<String, String> entry : overrides.entrySet()) {
                if (normalizeDbType(entry.getKey()).equals(key)) {
                    return entry.getValue().trim();
                }
            }
        }
        return DEFAULT_MAPPING.getOrDefault(key, "Object");
    }

    /**
     * 取类型简单名（字段声明中使用的名称）
     */
    public static String simpleName(String javaType) {
        if (javaType == null || javaType.isBlank()) {
            return "Object";
        }
        String t = javaType.trim();
        String suffix = "";
        if (t.endsWith("[]")) {
            suffix = "[]";
            t = t.substring(0, t.length() - 2);
        }
        int dot = t.lastIndexOf('.');
        if (dot >= 0) {
            t = t.substring(dot + 1);
        }
        return t + suffix;
    }

    /**
     * 取需要 import 的包名，无需 import 时返回 null
     */
    public static String importPackage(String javaType) {
        if (javaType == null || javaType.isBlank()) {
            return null;
        }
        String t = javaType.trim();
        if (t.endsWith("[]")) {
            return null;
        }
        int dot = t.lastIndexOf('.');
        if (dot >= 0) {
            return t.substring(0, dot);
        }
        return SIMPLE_IMPORTS.get(t);
    }
}
