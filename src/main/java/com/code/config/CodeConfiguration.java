package com.code.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;

/**
 * 根据 config 文件创建配置对象与数据源
 */
@Configuration
public class CodeConfiguration {

    @Bean
    public CodeConfig codeConfig() {
        return CodeConfigLoader.load();
    }

    @Bean(destroyMethod = "close")
    public DataSource dataSource(CodeConfig config) {
        CodeConfig.Database database = config.getDatabase();
        HikariConfig hikari = new HikariConfig();
        hikari.setJdbcUrl(database.getUrl());
        hikari.setUsername(database.getUsername());
        hikari.setPassword(database.getPassword());
        if (database.getDriverClassName() != null && !database.getDriverClassName().isBlank()) {
            hikari.setDriverClassName(database.getDriverClassName());
        }
        hikari.setPoolName("code");
        hikari.setMaximumPoolSize(3);
        hikari.setMinimumIdle(0);
        hikari.setConnectionTimeout(5000);
        // 数据库暂时连接不上时不阻止应用启动，访问接口时再返回连接错误
        hikari.setInitializationFailTimeout(-1);
        return new HikariDataSource(hikari);
    }
}
