package com.code.model;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 表元数据：来自数据库元信息或粘贴的建表语句
 */
@Data
public class TableMeta {

    /**
     * 表名（原始名称；确认页面可覆盖为生成时使用的表名）
     */
    private String name;

    /**
     * 可选：生成时使用的类名（确认页面可修改；为空则按表名自动推导）
     */
    private String className;

    /**
     * 可选：Controller 的接口地址（@RequestMapping 路径，确认页面“地址”字段；为空则按配置 apiPath 默认规则生成）
     */
    private String apiPath;

    /**
     * 表注释
     */
    private String comment = "";

    /**
     * 字段列表
     */
    private List<ColumnMeta> columns = new ArrayList<>();
}
