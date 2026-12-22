package com.code.model;

import lombok.Data;

import java.util.List;

/**
 * 按建表语句生成代码的请求
 */
@Data
public class GenerateDdlRequest {

    /**
     * CREATE TABLE 语句，可包含多条
     */
    private String ddl;

    /**
     * 生成方式：zip / directory（为空则使用配置默认值）
     */
    private String outputMode;

    /**
     * 包名（为空则使用配置默认值）
     */
    private String packageName;

    /**
     * 模块名（必填；不传或为 null 则使用配置默认值，最终为空会报错）
     */
    private String moduleName;

    /**
     * 作者（为空则使用配置默认值）
     */
    private String author;

    /**
     * 自定义项目根路径（directory 模式；为空则使用配置默认值/默认当前项目目录）
     */
    private String projectPath;

    /**
     * 确认页面中修改过的每张表选项（按 originalTableName 匹配，可为空）
     */
    private List<TableOption> tables;
}
