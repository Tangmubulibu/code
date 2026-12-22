package com.code.util;

/**
 * 命名转换工具
 */
public final class NamingUtils {

    private NamingUtils() {
    }

    /**
     * 转小驼峰：sys_user -> sysUser、userName -> userName
     */
    public static String toCamelCase(String name) {
        if (name == null || name.isBlank()) {
            return "";
        }
        String s = name.trim();
        if (!containsSeparator(s)) {
            if (s.equals(s.toUpperCase())) {
                s = s.toLowerCase();
            }
            return Character.toLowerCase(s.charAt(0)) + s.substring(1);
        }
        String[] parts = s.split("[^A-Za-z0-9]+");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            String lower = part.toLowerCase();
            if (sb.length() == 0) {
                sb.append(lower);
            } else {
                sb.append(Character.toUpperCase(lower.charAt(0))).append(lower.substring(1));
            }
        }
        return sb.toString();
    }

    /**
     * 转大驼峰：sys_user -> SysUser、user_name -> UserName
     */
    public static String toPascalCase(String name) {
        String camel = toCamelCase(name);
        if (camel.isEmpty()) {
            return "";
        }
        return Character.toUpperCase(camel.charAt(0)) + camel.substring(1);
    }

    /**
     * 去掉标识符两侧的引号（反引号、双引号、方括号）
     */
    public static String unquote(String identifier) {
        if (identifier == null) {
            return "";
        }
        String s = identifier.trim();
        if (s.length() >= 2) {
            char first = s.charAt(0);
            char last = s.charAt(s.length() - 1);
            if ((first == '`' && last == '`') || (first == '"' && last == '"') || (first == '[' && last == ']')) {
                return s.substring(1, s.length() - 1).replace("``", "`").replace("\"\"", "\"");
            }
        }
        return s;
    }

    /**
     * 从带库名/模式名的标识符中取最后一段：`db`.`sys_user` -> sys_user
     */
    public static String lastIdentifier(String qualifiedName) {
        if (qualifiedName == null) {
            return "";
        }
        String trimmed = qualifiedName.trim();
        int lastDot = -1;
        char quote = 0;
        for (int i = 0; i < trimmed.length(); i++) {
            char c = trimmed.charAt(i);
            if (quote != 0) {
                if (c == quote) {
                    quote = 0;
                }
            } else if (c == '`' || c == '"') {
                quote = c;
            } else if (c == '[') {
                quote = ']';
            } else if (c == '.') {
                lastDot = i;
            }
        }
        String part = lastDot >= 0 ? trimmed.substring(lastDot + 1) : trimmed;
        return unquote(part.trim());
    }

    private static boolean containsSeparator(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (!Character.isLetterOrDigit(c)) {
                return true;
            }
        }
        return false;
    }
}
