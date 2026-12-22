package com.code.service.impl;

import com.code.model.ColumnMeta;
import com.code.model.TableMeta;
import com.code.service.DdlParser;
import com.code.util.NamingUtils;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 轻量级 CREATE TABLE 解析器，主要面向 MySQL 风格建表语句。
 * 支持字段名、字段类型、长度、注释、NOT NULL、默认值、自增、主键（列级/表级）。
 */
@Service
public class SimpleDdlParser implements DdlParser {

    private static final Pattern CREATE_TABLE = Pattern.compile(
            "(?is)\\bCREATE\\s+(?:TEMPORARY\\s+)?TABLE\\s+(?:IF\\s+NOT\\s+EXISTS\\s+)?");

    private static final Pattern PRIMARY_KEY = Pattern.compile(
            "(?is)\\bPRIMARY\\s+KEY\\s*\\(([^)]*)\\)");

    private static final Pattern COMMENT = Pattern.compile(
            "(?is)\\bCOMMENT\\s*(?:=\\s*)?('(?:[^'\\\\]|\\\\.|'')*'|\"(?:[^\"\\\\]|\\\\.|\"\")*\")");

    private static final Pattern DEFAULT_VALUE = Pattern.compile(
            "(?is)\\bDEFAULT\\s+((?:'(?:[^'\\\\]|\\\\.|'')*'|\"(?:[^\"\\\\]|\\\\.|\"\")*\")|\\([^)]*\\)|[^\\s,]+)");

    @Override
    public List<TableMeta> parse(String ddl) {
        if (ddl == null || ddl.isBlank()) {
            throw new IllegalArgumentException("请输入建表语句");
        }
        String sql = stripComments(ddl);
        Matcher matcher = CREATE_TABLE.matcher(sql);
        List<TableMeta> tables = new ArrayList<>();

        while (matcher.find()) {
            int nameStart = matcher.end();
            int openParen = findNextOpenParen(sql, nameStart);
            if (openParen < 0) {
                continue;
            }
            String rawName = sql.substring(nameStart, openParen).trim();
            String tableName = NamingUtils.lastIdentifier(rawName);
            if (tableName.isEmpty()) {
                continue;
            }
            int closeParen = findMatchingParen(sql, openParen);
            if (closeParen < 0) {
                throw new IllegalArgumentException("建表语句括号不匹配: " + tableName);
            }
            String body = sql.substring(openParen + 1, closeParen);
            int optionsEnd = findStatementEnd(sql, closeParen + 1);
            String options = sql.substring(closeParen + 1, optionsEnd);

            TableMeta table = new TableMeta();
            table.setName(tableName);
            table.setComment(extractTableComment(options));
            parseColumns(table, body);
            if (table.getColumns().isEmpty()) {
                throw new IllegalArgumentException("未能从建表语句中解析出字段: " + tableName);
            }
            tables.add(table);
        }

        if (tables.isEmpty()) {
            throw new IllegalArgumentException("未解析到 CREATE TABLE 建表语句");
        }
        return tables;
    }

    private void parseColumns(TableMeta table, String body) {
        Map<String, ColumnMeta> columnMap = new LinkedHashMap<>();
        List<String> primaryKeys = new ArrayList<>();

        for (String item : splitTopLevel(body)) {
            String trimmed = item.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            if (isConstraint(trimmed)) {
                Matcher pk = PRIMARY_KEY.matcher(trimmed);
                while (pk.find()) {
                    for (String col : pk.group(1).split(",")) {
                        String name = NamingUtils.unquote(col.trim());
                        if (!name.isEmpty()) {
                            primaryKeys.add(name);
                        }
                    }
                }
                continue;
            }
            ColumnMeta column = parseColumn(trimmed);
            if (column != null) {
                columnMap.put(column.getName(), column);
            }
        }

        for (String pk : primaryKeys) {
            for (ColumnMeta column : columnMap.values()) {
                if (column.getName().equalsIgnoreCase(pk)) {
                    column.setPrimaryKey(true);
                }
            }
        }
        table.getColumns().addAll(columnMap.values());
    }

    private boolean isConstraint(String definition) {
        String upper = definition.toUpperCase(Locale.ROOT);
        return upper.startsWith("PRIMARY KEY")
                || upper.startsWith("CONSTRAINT")
                || upper.startsWith("UNIQUE ")
                || upper.startsWith("KEY ")
                || upper.startsWith("INDEX ")
                || upper.startsWith("FULLTEXT ")
                || upper.startsWith("SPATIAL ")
                || upper.startsWith("FOREIGN KEY")
                || upper.startsWith("CHECK");
    }

    private ColumnMeta parseColumn(String definition) {
        int len = definition.length();
        int pos = 0;
        while (pos < len && Character.isWhitespace(definition.charAt(pos))) {
            pos++;
        }

        // 字段名（可能被反引号/双引号/方括号包裹）
        String columnName;
        char first = pos < len ? definition.charAt(pos) : 0;
        if (first == '`' || first == '"' || first == '[') {
            char close = first == '[' ? ']' : first;
            int end = findClosingQuote(definition, pos, close);
            if (end < 0) {
                return null;
            }
            columnName = NamingUtils.unquote(definition.substring(pos, end + 1));
            pos = end + 1;
        } else {
            int start = pos;
            while (pos < len && !Character.isWhitespace(definition.charAt(pos)) && definition.charAt(pos) != '(') {
                pos++;
            }
            columnName = definition.substring(start, pos).trim();
        }
        if (columnName.isEmpty()) {
            return null;
        }

        while (pos < len && Character.isWhitespace(definition.charAt(pos))) {
            pos++;
        }

        // 类型名
        int typeStart = pos;
        while (pos < len && (Character.isLetterOrDigit(definition.charAt(pos)) || definition.charAt(pos) == '_')) {
            pos++;
        }
        String typeName = definition.substring(typeStart, pos).toLowerCase(Locale.ROOT);
        if (typeName.isEmpty()) {
            return null;
        }

        // 多词类型：double precision / character varying
        int save = pos;
        int nextPos = skipSpaces(definition, pos);
        int wordStart = nextPos;
        while (nextPos < len && Character.isLetter(definition.charAt(nextPos))) {
            nextPos++;
        }
        String nextWord = definition.substring(wordStart, nextPos).toLowerCase(Locale.ROOT);
        if ("double".equals(typeName) && "precision".equals(nextWord)) {
            typeName = "double precision";
            pos = nextPos;
        } else if (("character".equals(typeName) || "char".equals(typeName)) && "varying".equals(nextWord)) {
            typeName = "varchar";
            pos = nextPos;
        } else {
            pos = save;
        }

        // 类型参数
        Integer length = null;
        Integer scale = null;
        pos = skipSpaces(definition, pos);
        if (pos < len && definition.charAt(pos) == '(') {
            int close = findMatchingParen(definition, pos);
            if (close < 0) {
                return null;
            }
            String params = definition.substring(pos + 1, close);
            String[] parts = params.split(",");
            length = parseInteger(parts.length > 0 ? parts[0] : null);
            scale = parseInteger(parts.length > 1 ? parts[1] : null);
            pos = close + 1;
        }

        String rest = definition.substring(Math.min(pos, len));

        // 先提取 COMMENT 与 DEFAULT，避免字符串里的关键字干扰后续判断
        String comment = "";
        Matcher commentMatcher = COMMENT.matcher(rest);
        if (commentMatcher.find()) {
            comment = unquoteString(commentMatcher.group(1));
            rest = blankOut(rest, commentMatcher.start(), commentMatcher.end());
        }
        String defaultValue = null;
        Matcher defaultMatcher = DEFAULT_VALUE.matcher(rest);
        if (defaultMatcher.find()) {
            defaultValue = unquoteString(defaultMatcher.group(1));
            rest = blankOut(rest, defaultMatcher.start(), defaultMatcher.end());
        }

        String upperRest = rest.toUpperCase(Locale.ROOT);
        ColumnMeta column = new ColumnMeta();
        column.setName(columnName);
        column.setComment(comment);
        column.setDbType(typeName);
        column.setLength(length);
        column.setScale(scale);
        column.setNullable(!upperRest.matches("(?s).*\\bNOT\\s+NULL\\b.*"));
        column.setPrimaryKey(upperRest.matches("(?s).*\\bPRIMARY\\s+KEY\\b.*"));
        boolean autoIncrement = upperRest.matches("(?s).*\\bAUTO_INCREMENT\\b.*")
                || upperRest.matches("(?s).*\\bAUTOINCREMENT\\b.*")
                || "serial".equals(typeName) || "bigserial".equals(typeName) || "smallserial".equals(typeName);
        column.setAutoIncrement(autoIncrement);
        column.setDefaultValue(defaultValue);
        return column;
    }

    private String extractTableComment(String options) {
        if (options == null || options.isBlank()) {
            return "";
        }
        Matcher matcher = COMMENT.matcher(options);
        if (matcher.find()) {
            return unquoteString(matcher.group(1));
        }
        return "";
    }

    private List<String> splitTopLevel(String text) {
        List<String> items = new ArrayList<>();
        int depth = 0;
        char quote = 0;
        int start = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quote != 0) {
                if (c == '\\' && i + 1 < text.length()) {
                    i++;
                } else if (c == quote) {
                    quote = 0;
                }
                continue;
            }
            if (c == '\'' || c == '"' || c == '`') {
                quote = c;
            } else if (c == '(') {
                depth++;
            } else if (c == ')') {
                depth--;
            } else if (c == ',' && depth == 0) {
                items.add(text.substring(start, i));
                start = i + 1;
            }
        }
        items.add(text.substring(start));
        return items;
    }

    private int findNextOpenParen(String sql, int from) {
        char quote = 0;
        for (int i = from; i < sql.length(); i++) {
            char c = sql.charAt(i);
            if (quote != 0) {
                if (c == '\\' && quote != '`' && i + 1 < sql.length()) {
                    i++;
                } else if (c == quote) {
                    quote = 0;
                }
                continue;
            }
            if (c == '\'' || c == '"' || c == '`') {
                quote = c;
            } else if (c == '(') {
                return i;
            }
        }
        return -1;
    }

    private int findMatchingParen(String text, int openIndex) {
        int depth = 0;
        char quote = 0;
        for (int i = openIndex; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quote != 0) {
                if (c == '\\' && quote != '`' && i + 1 < text.length()) {
                    i++;
                } else if (c == quote) {
                    quote = 0;
                }
                continue;
            }
            if (c == '\'' || c == '"' || c == '`') {
                quote = c;
            } else if (c == '(') {
                depth++;
            } else if (c == ')') {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }
        return -1;
    }

    private int findStatementEnd(String sql, int from) {
        int end = sql.length();
        char quote = 0;
        for (int i = from; i < sql.length(); i++) {
            char c = sql.charAt(i);
            if (quote != 0) {
                if (c == '\\' && quote != '`' && i + 1 < sql.length()) {
                    i++;
                } else if (c == quote) {
                    quote = 0;
                }
                continue;
            }
            if (c == '\'' || c == '"' || c == '`') {
                quote = c;
            } else if (c == ';') {
                end = i;
                break;
            }
        }
        Matcher nextCreate = CREATE_TABLE.matcher(sql);
        nextCreate.region(from, end);
        if (nextCreate.find()) {
            end = nextCreate.start();
        }
        return end;
    }

    private int findClosingQuote(String text, int start, char close) {
        char first = text.charAt(start);
        for (int i = start + 1; i < text.length(); i++) {
            char c = text.charAt(i);
            if (first != '[' && c == '\\' && i + 1 < text.length()) {
                i++;
                continue;
            }
            if (c == close) {
                return i;
            }
        }
        return -1;
    }

    private String stripComments(String sql) {
        StringBuilder sb = new StringBuilder(sql.length());
        char quote = 0;
        for (int i = 0; i < sql.length(); i++) {
            char c = sql.charAt(i);
            if (quote != 0) {
                sb.append(c);
                if (c == '\\' && quote != '`' && i + 1 < sql.length()) {
                    sb.append(sql.charAt(++i));
                } else if (c == quote) {
                    quote = 0;
                }
                continue;
            }
            if (c == '\'' || c == '"' || c == '`') {
                quote = c;
                sb.append(c);
            } else if (c == '-' && i + 1 < sql.length() && sql.charAt(i + 1) == '-') {
                while (i < sql.length() && sql.charAt(i) != '\n') {
                    i++;
                }
                sb.append('\n');
            } else if (c == '#') {
                while (i < sql.length() && sql.charAt(i) != '\n') {
                    i++;
                }
                sb.append('\n');
            } else if (c == '/' && i + 1 < sql.length() && sql.charAt(i + 1) == '*') {
                i += 2;
                while (i + 1 < sql.length() && !(sql.charAt(i) == '*' && sql.charAt(i + 1) == '/')) {
                    i++;
                }
                i++;
                sb.append(' ');
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private String unquoteString(String literal) {
        if (literal == null) {
            return "";
        }
        String s = literal.trim();
        if (s.length() < 2) {
            return s;
        }
        char q = s.charAt(0);
        if (q != '\'' && q != '"') {
            return s;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i < s.length() - 1; i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length() - 1) {
                char n = s.charAt(++i);
                switch (n) {
                    case 'n' -> sb.append('\n');
                    case 't' -> sb.append('\t');
                    case 'r' -> sb.append('\r');
                    default -> sb.append(n);
                }
            } else if (c == q && i + 1 < s.length() - 1 && s.charAt(i + 1) == q) {
                sb.append(q);
                i++;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private String blankOut(String text, int start, int end) {
        return text.substring(0, start) + " ".repeat(Math.max(0, end - start)) + text.substring(end);
    }

    private int skipSpaces(String text, int from) {
        int pos = from;
        while (pos < text.length() && Character.isWhitespace(text.charAt(pos))) {
            pos++;
        }
        return pos;
    }

    private Integer parseInteger(String text) {
        if (text == null) {
            return null;
        }
        String t = text.trim();
        if (t.isEmpty() || !t.chars().allMatch(Character::isDigit)) {
            return null;
        }
        try {
            return Integer.parseInt(t);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
