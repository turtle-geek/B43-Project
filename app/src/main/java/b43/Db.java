package b43;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public final class Db implements AutoCloseable {
    public static final class Result {
        public final List<String> columns;
        public final List<Object[]> rows;

        Result(List<String> columns, List<Object[]> rows) {
            this.columns = columns;
            this.rows = rows;
        }

        public boolean isEmpty() {
            return rows.isEmpty();
        }

        public int size() {
            return rows.size();
        }

        public Object get(int row, int col) {
            return rows.get(row)[col];
        }
    }

    public interface TxWork<T> {
        T run() throws SQLException;
    }

    private final Connection conn;

    public Db(String url, String user, String password) throws SQLException {
        conn = DriverManager.getConnection(url, user, password);
    }

    private PreparedStatement prepare(String sql, Object... params) throws SQLException {
        PreparedStatement stmt = conn.prepareStatement(sql);

        for (int i = 0; i < params.length; i++) {
            if (params[i] == null) {
                stmt.setNull(i + 1, Types.NULL);
            } else {
                stmt.setObject(i + 1, params[i]);
            }
        }

        return stmt;
    }

    public Result query(String sql, Object... params) throws SQLException {
        try (PreparedStatement stmt = prepare(sql, params);
             ResultSet rs = stmt.executeQuery()) {

            ResultSetMetaData meta = rs.getMetaData();
            int colCount = meta.getColumnCount();

            List<String> colNames = new ArrayList<>();

            for (int i = 1; i <= colCount; i++) {
                colNames.add(meta.getColumnLabel(i));
            }

            List<Object[]> rowList = new ArrayList<>();

            while (rs.next()) {
                Object[] row = new Object[colCount];

                for (int i = 0; i < colCount; i++) {
                    row[i] = rs.getObject(i + 1);
                }

                rowList.add(row);
            }

            return new Result(colNames, rowList);
        }
    }

    public Object scalar(String sql, Object... params) throws SQLException {
        Result res = query(sql, params);

        if (res.isEmpty()) {
            return null;
        }
        return res.get(0, 0);
    }

    public boolean exists(String sql, Object... params) throws SQLException {
        try (PreparedStatement stmt = prepare(sql, params);
             ResultSet rs = stmt.executeQuery()) {
            return rs.next();
        }
    }

    public int update(String sql, Object... params) throws SQLException {
        try (PreparedStatement stmt = prepare(sql, params)) {
            return stmt.executeUpdate();
        }
    }

    public <T> T tx(TxWork<T> work) throws SQLException {
        conn.setAutoCommit(false);

        try {
            T result = work.run();
            conn.commit();
            return result;
        } catch (SQLException | RuntimeException e) {
            conn.rollback();
            throw e;
        } finally {
            conn.setAutoCommit(true);
        }
    }

    @Override
    public void close() throws SQLException {
        conn.close();
    }
}
