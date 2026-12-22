package vn.ketoan.tenant;

import javax.sql.DataSource;

import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import com.zaxxer.hikari.HikariDataSource;

/**
 * DataSource của ứng dụng = pool Hikari bọc bởi {@link TenantAwareDataSource}.
 * Flyway dùng DataSource riêng (user chủ sở hữu) do khai báo spring.flyway.url/user.
 */
@Configuration
public class DataSourceConfig {

    @Bean
    @Primary
    public DataSource dataSource(DataSourceProperties properties) {
        HikariDataSource pool = properties.initializeDataSourceBuilder().type(HikariDataSource.class).build();
        pool.setPoolName("ketoan-app");
        pool.setMaximumPoolSize(20);
        return new TenantAwareDataSource(pool);
    }
}
