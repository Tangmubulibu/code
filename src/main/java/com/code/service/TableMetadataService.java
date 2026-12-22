package com.code.service;

import com.code.model.TableMeta;

import java.util.List;

/**
 * 数据库表元数据读取
 */
public interface TableMetadataService {

    /**
     * 获取当前连接数据库中所有表（仅表名、注释）
     */
    List<TableMeta> listTables();

    /**
     * 获取指定表的结构（含字段信息）
     */
    TableMeta getTable(String tableName);
}
