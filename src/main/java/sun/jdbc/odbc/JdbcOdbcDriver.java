package sun.jdbc.odbc;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.DriverPropertyInfo;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Logger;

public class JdbcOdbcDriver implements Driver {
    private static final String URL = "jdbc:odbc:library";
    private static final LibraryStore STORE = new LibraryStore();

    static {
        resetDatabase();
        try {
            DriverManager.registerDriver(new JdbcOdbcDriver());
        } catch (SQLException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    public static void resetDatabase() {
        STORE.reset();
    }

    public Connection connect(String url, Properties info) throws SQLException {
        if (!acceptsURL(url)) {
            return null;
        }
        return (Connection) Proxy.newProxyInstance(
            JdbcOdbcDriver.class.getClassLoader(),
            new Class<?>[]{Connection.class},
            new ConnectionHandler()
        );
    }

    public boolean acceptsURL(String url) {
        return URL.equalsIgnoreCase(url);
    }

    public DriverPropertyInfo[] getPropertyInfo(String url, Properties info) {
        return new DriverPropertyInfo[0];
    }

    public int getMajorVersion() {
        return 1;
    }

    public int getMinorVersion() {
        return 0;
    }

    public boolean jdbcCompliant() {
        return false;
    }

    public Logger getParentLogger() throws SQLFeatureNotSupportedException {
        throw new SQLFeatureNotSupportedException();
    }

    private static final class ConnectionHandler implements InvocationHandler {
        private boolean closed;

        public Object invoke(Object proxy, Method method, Object[] arguments) throws Throwable {
            String name = method.getName();
            if ("createStatement".equals(name)) {
                return Proxy.newProxyInstance(
                    JdbcOdbcDriver.class.getClassLoader(),
                    new Class<?>[]{Statement.class},
                    new StatementHandler()
                );
            }
            if ("prepareStatement".equals(name)) {
                String sql = String.valueOf(arguments[0]);
                return Proxy.newProxyInstance(
                    JdbcOdbcDriver.class.getClassLoader(),
                    new Class<?>[]{PreparedStatement.class},
                    new PreparedStatementHandler(sql)
                );
            }
            if ("close".equals(name)) {
                closed = true;
                return null;
            }
            if ("isClosed".equals(name)) {
                return Boolean.valueOf(closed);
            }
            if ("unwrap".equals(name)) {
                return null;
            }
            if ("isWrapperFor".equals(name)) {
                return Boolean.FALSE;
            }
            return defaultValue(method.getReturnType());
        }
    }

    private static class StatementHandler implements InvocationHandler {
        private boolean closed;

        public Object invoke(Object proxy, Method method, Object[] arguments) throws Throwable {
            String name = method.getName();
            if ("executeQuery".equals(name)) {
                String sql = String.valueOf(arguments[0]);
                return resultSet(STORE.executeQuery(sql, new HashMap<Integer, Object>()).getRows());
            }
            if ("executeUpdate".equals(name)) {
                String sql = String.valueOf(arguments[0]);
                return Integer.valueOf(STORE.executeUpdate(sql, new HashMap<Integer, Object>()));
            }
            if ("close".equals(name)) {
                closed = true;
                return null;
            }
            if ("isClosed".equals(name)) {
                return Boolean.valueOf(closed);
            }
            if ("unwrap".equals(name)) {
                return null;
            }
            if ("isWrapperFor".equals(name)) {
                return Boolean.FALSE;
            }
            return defaultValue(method.getReturnType());
        }
    }

    private static final class PreparedStatementHandler extends StatementHandler {
        private final String sql;
        private final Map<Integer, Object> parameters = new HashMap<Integer, Object>();

        private PreparedStatementHandler(String sql) {
            this.sql = sql;
        }

        public Object invoke(Object proxy, Method method, Object[] arguments) throws Throwable {
            String name = method.getName();
            if ("setString".equals(name) || "setDate".equals(name) || "setBigDecimal".equals(name)) {
                Integer index = Integer.valueOf(((Number) arguments[0]).intValue());
                parameters.put(index, arguments[1]);
                return null;
            }
            if ("executeQuery".equals(name)) {
                if (sql.indexOf('?') >= 0) {
                    return resultSet(STORE.executeQuery(expandSql(), new HashMap<Integer, Object>()).getRows());
                }
                return resultSet(STORE.executeQuery(sql, parameters).getRows());
            }
            if ("executeUpdate".equals(name)) {
                return Integer.valueOf(STORE.executeUpdate(sql, parameters));
            }
            if ("clearParameters".equals(name)) {
                parameters.clear();
                return null;
            }
            return super.invoke(proxy, method, arguments);
        }

        private String expandSql() {
            StringBuilder builder = new StringBuilder();
            int parameterIndex = 1;
            for (int index = 0; index < sql.length(); index++) {
                char current = sql.charAt(index);
                if (current == '?') {
                    builder.append(formatValue(parameters.get(Integer.valueOf(parameterIndex))));
                    parameterIndex++;
                } else {
                    builder.append(current);
                }
            }
            return builder.toString();
        }

        private String formatValue(Object value) {
            if (value == null) {
                return "null";
            }
            if (value instanceof Number) {
                return String.valueOf(value);
            }
            if (value instanceof Date) {
                return "'" + value.toString() + "'";
            }
            String text = String.valueOf(value).replace("'", "''");
            return "'" + text + "'";
        }
    }

    private static final class ResultSetHandler implements InvocationHandler {
        private final List<LibraryStore.ResultRow> rows;
        private int index = -1;
        private boolean closed;

        private ResultSetHandler(List<LibraryStore.ResultRow> rows) {
            this.rows = rows;
        }

        public Object invoke(Object proxy, Method method, Object[] arguments) throws Throwable {
            String name = method.getName();
            if ("next".equals(name)) {
                if (index + 1 < rows.size()) {
                    index++;
                    return Boolean.TRUE;
                }
                index = rows.size();
                return Boolean.FALSE;
            }
            if ("getString".equals(name)) {
                Object value = currentValue(arguments[0]);
                return value == null ? null : String.valueOf(value);
            }
            if ("getDate".equals(name)) {
                Object value = currentValue(arguments[0]);
                if (value == null) {
                    return null;
                }
                if (value instanceof Date) {
                    return value;
                }
                return Date.valueOf(String.valueOf(value));
            }
            if ("getBigDecimal".equals(name)) {
                Object value = currentValue(arguments[0]);
                if (value == null) {
                    return null;
                }
                if (value instanceof BigDecimal) {
                    return value;
                }
                return new BigDecimal(String.valueOf(value));
            }
            if ("getObject".equals(name)) {
                return currentValue(arguments[0]);
            }
            if ("deleteRow".equals(name)) {
                currentRow().delete();
                rows.remove(index);
                index--;
                return null;
            }
            if ("close".equals(name)) {
                closed = true;
                return null;
            }
            if ("isClosed".equals(name)) {
                return Boolean.valueOf(closed);
            }
            if ("wasNull".equals(name)) {
                return Boolean.FALSE;
            }
            if ("unwrap".equals(name)) {
                return null;
            }
            if ("isWrapperFor".equals(name)) {
                return Boolean.FALSE;
            }
            return defaultValue(method.getReturnType());
        }

        private Object currentValue(Object key) throws SQLException {
            LibraryStore.ResultRow row = currentRow();
            if (key instanceof Number) {
                return row.value(((Number) key).intValue());
            }
            return row.value(String.valueOf(key));
        }

        private LibraryStore.ResultRow currentRow() throws SQLException {
            if (index < 0 || index >= rows.size()) {
                throw new SQLException("Invalid cursor position");
            }
            return rows.get(index);
        }
    }

    private static ResultSet resultSet(List<LibraryStore.ResultRow> rows) {
        return (ResultSet) Proxy.newProxyInstance(
            JdbcOdbcDriver.class.getClassLoader(),
            new Class<?>[]{ResultSet.class},
            new ResultSetHandler(rows)
        );
    }

    private static Object defaultValue(Class<?> returnType) {
        if (Void.TYPE.equals(returnType)) {
            return null;
        }
        if (Boolean.TYPE.equals(returnType)) {
            return Boolean.FALSE;
        }
        if (Integer.TYPE.equals(returnType)) {
            return Integer.valueOf(0);
        }
        if (Long.TYPE.equals(returnType)) {
            return Long.valueOf(0L);
        }
        if (Double.TYPE.equals(returnType)) {
            return Double.valueOf(0.0D);
        }
        if (Float.TYPE.equals(returnType)) {
            return Float.valueOf(0.0F);
        }
        if (Short.TYPE.equals(returnType)) {
            return Short.valueOf((short) 0);
        }
        if (Byte.TYPE.equals(returnType)) {
            return Byte.valueOf((byte) 0);
        }
        if (Character.TYPE.equals(returnType)) {
            return Character.valueOf((char) 0);
        }
        return null;
    }
}
