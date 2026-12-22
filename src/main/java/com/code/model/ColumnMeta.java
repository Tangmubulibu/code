package com.code.model;

import lombok.Data;

/**
 * 字段元数据
 */
@Data
public class ColumnMeta {

    /**
     * 字段名（原始名称）
     */
    private String name;

    /**
     * 字段注释
     */
    private String comment = "";

    /**
     * 数据库字段类型（小写基础类型，如 varchar、bigint）
     */
    private String dbType;

    /**
     * 类型长度 / 精度
     */
    private Integer length;

    /**
     * 小数位数
     */
    private Integer scale;

    /**
     * 是否允许为空
     */
    private boolean nullable = true;

    /**
     * 是否主键
     */
    private boolean primaryKey;

    /**
     * 是否自增
     */
    private boolean autoIncrement;

    /**
     * 默认值（原始文本）
     */
    private String defaultValue;

    /**
     * Java 属性名（驼峰），由生成器填充
     */
    private String javaName;

    /**
     * Java 类型（简单名），由生成器填充
     */
    private String javaType;
}
