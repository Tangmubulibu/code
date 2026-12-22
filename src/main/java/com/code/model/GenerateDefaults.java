package com.code.model;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 生成确认页面的默认值（来自配置文件与表元数据）
 */
@Data
public class GenerateDefaults {

    /**
     * 包名（配置默认值）
     */
    private String packageName;

    /**
     * 模块名（配置默认值，确认页面必填、可修改）
     */
    private String moduleName;

    /**
     * 作者（配置默认值）
     */
    private String author;

    /**
     * 生成方式（配置默认值：zip / directory）
     */
    private String outputMode;

    /**
     * 项目路径默认值（已解析为绝对路径；directory 模式使用）
     */
    private String projectPath;

    /**
     * 每张表的默认选项
     */
    private List<TableOption> tables = new ArrayList<>();
}
