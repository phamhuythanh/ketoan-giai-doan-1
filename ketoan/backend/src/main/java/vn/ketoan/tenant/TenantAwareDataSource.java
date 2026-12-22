package vn.ketoan.tenant;

import java.io.Closeable;
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

import javax.sql.DataSource;

import org.springframework.jdbc.datasource.DelegatingDataSource;

/**
 * Mỗi lần lấy kết nối từ pool, gán công ty đang làm việc vào biến phiên của PostgreSQL
 * (app.company_id, app.system_admin). Các chính sách Row-Level Security trong CSDL dựa vào
 * hai biến này để chỉ cho đọc / ghi dữ liệu của đúng công ty.
 *
 * Luôn gán lại ở MỖI lần lấy kết nối (kể cả gán rỗng) để kết nối dùng lại từ pool không
 * mang theo công ty của request trước.
 */
public class TenantAwareDataSource extends DelegatingDataSource implements Closeable {

    private static final String SET_SQL =
            "SELECT set_config('app.company_id', ?, false), set_config('app.system_admin', ?, false)";

    public TenantAwareDataSource(DataSource target) {
        super(target);
    }

    @Override
    public Connection getConnection() throws SQLException {
        return prepare(super.getConnection());
    }

    @Override
    public Connection getConnection(String username, String password) throws SQLException {
        return prepare(super.getConnection(username, password));
    }

    private Connection prepare(Connection connection) throws SQLException {
        TenantContext.State state = TenantContext.get();
        String company = state != null && state.companyId() != null ? state.companyId().toString() : "";
        String systemAdmin = state != null && state.systemAdmin() ? "on" : "off";
        try (PreparedStatement ps = connection.prepareStatement(SET_SQL)) {
            ps.setString(1, company);
            ps.setString(2, systemAdmin);
            ps.execute();
        } catch (SQLException ex) {
            connection.close();
            throw ex;
        }
        return connection;
    }

    @Override
    public void close() throws IOException {
        if (getTargetDataSource() instanceof Closeable closeable) {
            closeable.close();
        }
    }
}
