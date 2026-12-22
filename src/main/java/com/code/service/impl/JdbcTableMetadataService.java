package com.code.service.impl;

import com.code.model.ColumnMeta;
import com.code.model.TableMeta;
import com.code.service.TableMetadataService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * 通过 JDBC 元数据读取表结构（使用应用当前连接的 DataSource）
 */
@Service
@RequiredArgsConstructor
public class JdbcTableMetadataService implements TableMetadataService {

    private final DataSource dataSource;

    @Override
    public List<TableMeta> listTables() {
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData meta = connection.getMetaData();
            String catalog = catalog(connection);
            String schema = schema(connection);
            List<TableMeta> tables = new ArrayList<>();
            try (ResultSet rs = meta.getTables(catalog, schema, "%", new String[]{"TABLE"})) {
                while (rs.next()) {
                    if (!matchSchema(schema, rs)) {
                        continue;
                    }
                    TableMeta table = new TableMeta();
                    table.setName(rs.getString("TABLE_NAME"));
                    table.setComment(nullToEmpty(rs.getString("REMARKS")));
                    tables.add(table);
                }
            }
            tables.sort(Comparator.comparing(TableMeta::getName, String.CASE_INSENSITIVE_ORDER));
            return tables;
        } catch (SQLException e) {
            throw new IllegalStateException("读取数据库表列表失败: " + e.getMessage(), e);
        }
    }

    @Override
    public TableMeta getTable(String tableName) {
        if (tableName == null || tableName.isBlank()) {
            throw new IllegalArgumentException("表名不能为空");
        }
        String name = tableName.trim();
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData meta = connection.getMetaData();
            String catalog = catalog(connection);
            String schema = schema(connection);

            TableMeta table = new TableMeta();
            table.setName(name);

            boolean found = false;
            try (ResultSet rs = meta.getTables(catalog, schema, "%", new String[]{"TABLE"})) {
                while (rs.next()) {
                    if (matchSchema(schema, rs) && name.equals(rs.getString("TABLE_NAME"))) {
                        found = true;
                        table.setComment(nullToEmpty(rs.getString("REMARKS")));
                        break;
                    }
                }
            }
            if (!found) {
                throw new IllegalArgumentException("数据表不存在: " + name);
            }

            Set<String> primaryKeys = new HashSet<>();
            try (ResultSet rs = meta.getPrimaryKeys(catalog, schema, name)) {
                while (rs.next()) {
                    primaryKeys.add(rs.getString("COLUMN_NAME"));
                }
            }

            Map<Integer, ColumnMeta> ordered = new TreeMap<>();
            int fallbackOrder = 0;
            try (ResultSet rs = meta.getColumns(catalog, schema, name, "%")) {
                while (rs.next()) {
                    if (!matchSchema(schema, rs) || !name.equals(rs.getString("TABLE_NAME"))) {
                        continue;
                    }
                    ColumnMeta column = new ColumnMeta();
                    column.setName(rs.getString("COLUMN_NAME"));
                    column.setDbType(normalizeTypeName(rs.getString("TYPE_NAME")));
                    int length = rs.getInt("COLUMN_SIZE");
                    column.setLength(rs.wasNull() ? null : length);
                    int scale = rs.getInt("DECIMAL_DIGITS");
                    column.setScale(rs.wasNull() ? null : scale);
                    column.setNullable(rs.getInt("NULLABLE") != DatabaseMetaData.columnNoNulls);
                    column.setComment(nullToEmpty(rs.getString("REMARKS")));
                    column.setDefaultValue(rs.getString("COLUMN_DEF"));
                    column.setAutoIncrement("YES".equalsIgnoreCase(rs.getString("IS_AUTOINCREMENT")));
                    column.setPrimaryKey(primaryKeys.contains(column.getName()));
                    int ordinal = rs.getInt("ORDINAL_POSITION");
                    if (rs.wasNull()) {
                        ordinal = ++fallbackOrder;
                    }
                    ordered.put(ordinal, column);
                }
            }
            if (ordered.isEmpty()) {
                throw new IllegalArgumentException("数据表不存在或无字段: " + name);
            }
            table.setColumns(new ArrayList<>(ordered.values()));
            return table;
        } catch (SQLException e) {
            throw new IllegalStateException("读取数据表结构失败[" + name + "]: " + e.getMessage(), e);
        }
    }

    private boolean matchSchema(String schema, ResultSet rs) throws SQLException {
        if (schema == null || schema.isBlank()) {
            return true;
        }
        String rowSchema = rs.getString("TABLE_SCHEM");
        return rowSchema == null || schema.equals(rowSchema);
    }

    private String normalizeTypeName(String typeName) {
        if (typeName == null) {
            return "";
        }
        String t = typeName.trim().toLowerCase(Locale.ROOT);
        int idx = t.indexOf('(');
        if (idx >= 0) {
            t = t.substring(0, idx).trim();
        }
        return t;
    }

    private String catalog(Connection connection) {
        try {
            return connection.getCatalog();
        } catch (SQLException e) {
            return null;
        }
    }

    private String schema(Connection connection) {
        try {
            return connection.getSchema();
        } catch (SQLException | AbstractMethodError e) {
            return null;
        }
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value.trim();
    }
}
