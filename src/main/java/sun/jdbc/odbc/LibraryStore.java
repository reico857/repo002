package sun.jdbc.odbc;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class LibraryStore {
    private static final String NORMAL = "\u6B63\u5E38";
    private static final String ON_SHELF = "\u5728\u67B6";
    private static final String BORROWED = "\u79BB\u67B6";
    private static final String NOT_RENEWED = "\u5426";
    private static final String COMPUTER = "\u8BA1\u7B97\u673A";
    private static final String SOFTWARE = "\u8F6F\u4EF6\u5DE5\u7A0B";
    private static final String DATABASE = "\u6570\u636E\u5E93";
    private static final String LIBRARY = "\u56FE\u4E66\u9986";
    private static final String TEACHER = "\u6559\u5E08";
    private static final String STUDENT = "\u5B66\u751F";
    private static final String MALE = "\u7537";
    private static final String FEMALE = "\u5973";

    private final List<LinkedHashMap<String, Object>> loginRows = new ArrayList<LinkedHashMap<String, Object>>();
    private final List<LinkedHashMap<String, Object>> userRows = new ArrayList<LinkedHashMap<String, Object>>();
    private final List<LinkedHashMap<String, Object>> bookRows = new ArrayList<LinkedHashMap<String, Object>>();
    private final List<LinkedHashMap<String, Object>> borrowRows = new ArrayList<LinkedHashMap<String, Object>>();
    private final List<LinkedHashMap<String, Object>> punishmentRows = new ArrayList<LinkedHashMap<String, Object>>();

    synchronized void reset() {
        loginRows.clear();
        userRows.clear();
        bookRows.clear();
        borrowRows.clear();
        punishmentRows.clear();

        loginRows.add(row(
            "user_name", "admin",
            "psw", "admin"
        ));
        loginRows.add(row(
            "user_name", "guest",
            "psw", "guest"
        ));

        userRows.add(row(
            "user_name", "ADMIN_USER",
            "user_sex", MALE,
            "user_status", TEACHER,
            "user_office", LIBRARY,
            "user_cardnumber", "A1000",
            "user_registerdate", date("2024-01-01"),
            "user_canceldate", date("2030-01-01"),
            "user_state", NORMAL
        ));
        userRows.add(row(
            "user_name", "GUEST_USER",
            "user_sex", FEMALE,
            "user_status", STUDENT,
            "user_office", "SE_DEPT",
            "user_cardnumber", "G1000",
            "user_registerdate", date("2025-01-01"),
            "user_canceldate", date("2029-01-01"),
            "user_state", NORMAL
        ));

        bookRows.add(row(
            "bookname", "Java Core",
            "bannercode", "B1001",
            "kindnumber", "TP312",
            "kindname", COMPUTER,
            "positionnumber", "A-01-01",
            "publishingcompany", "Sample Press",
            "publishtime", date("2024-03-01"),
            "putintime", date("2024-04-01"),
            "price", money("88.00"),
            "state", ON_SHELF,
            "introduction", "Java development reference",
            "author", "Author A"
        ));
        bookRows.add(row(
            "bookname", "Refactoring Practice",
            "bannercode", "B1002",
            "kindnumber", "TP311",
            "kindname", SOFTWARE,
            "positionnumber", "A-01-02",
            "publishingcompany", "Tech Books",
            "publishtime", date("2023-08-01"),
            "putintime", date("2024-01-15"),
            "price", money("69.00"),
            "state", ON_SHELF,
            "introduction", "Used for search and report flows",
            "author", "Author B"
        ));
        bookRows.add(row(
            "bookname", "Database Systems",
            "bannercode", "B1003",
            "kindnumber", "TP311.13",
            "kindname", DATABASE,
            "positionnumber", "B-02-01",
            "publishingcompany", "Education Press",
            "publishtime", date("2022-09-01"),
            "putintime", date("2024-05-10"),
            "price", money("59.00"),
            "state", BORROWED,
            "introduction", "Seeded borrowed book",
            "author", "Author C"
        ));

        borrowRows.add(row(
            "user_cardnumber", "A1000",
            "bannercode", "B1003",
            "borrowdate", date("2026-05-01"),
            "receivedate", date("2026-05-20"),
            "renew", NOT_RENEWED
        ));
    }

    synchronized QueryResult executeQuery(String sql, Map<Integer, Object> parameters) throws SQLException {
        String normalized = normalize(sql);
        String lower = normalized.toLowerCase(Locale.ROOT);

        if (lower.startsWith("select * from login where")) {
            Matcher matcher = matcher(normalized, "select \\* from login where user_name='([^']*)' and psw='([^']*)'");
            String userName = matcher.group(1);
            String password = matcher.group(2);
            return rows(filter(loginRows, "user_name", userName, "psw", password));
        }

        if (lower.startsWith("select * from user where user_cardnumber='")) {
            String cardNumber = quotedValue(normalized, "user_cardnumber");
            return rows(filter(userRows, "user_cardnumber", cardNumber));
        }

        if (lower.equals("select user_canceldate from user")) {
            List<ResultRow> resultRows = new ArrayList<ResultRow>();
            for (int index = 0; index < userRows.size(); index++) {
                final LinkedHashMap<String, Object> row = userRows.get(index);
                LinkedHashMap<String, Object> values = new LinkedHashMap<String, Object>();
                values.put("user_canceldate", row.get("user_canceldate"));
                resultRows.add(new ResultRow(values, new DeleteAction() {
                    public void delete() {
                        userRows.remove(row);
                    }
                }));
            }
            return new QueryResult(resultRows);
        }

        if (lower.startsWith("select * from borrow where user_cardnumber='")) {
            String cardNumber = quotedValue(normalized, "user_cardnumber");
            return rows(filter(borrowRows, "user_cardnumber", cardNumber));
        }

        if (lower.startsWith("select state from book where bannercode='")) {
            String bannerCode = quotedValue(normalized, "bannercode");
            return rows(selectColumns(filter(bookRows, "bannercode", bannerCode), "state"));
        }

        if (lower.startsWith("select sum_account from punishment where user_cardnumber='")) {
            String cardNumber = quotedValue(normalized, "user_cardnumber");
            return rows(selectColumns(filter(punishmentRows, "user_cardnumber", cardNumber), "sum_account"));
        }

        if (lower.startsWith("select receivedate,user_cardnumber from borrow where bannercode='")) {
            String bannerCode = quotedValue(normalized, "bannercode");
            return rows(selectColumns(filter(borrowRows, "bannercode", bannerCode), "receivedate", "user_cardnumber"));
        }

        if (lower.startsWith("select receivedate,user_cardnumber,renew from borrow where bannercode='")) {
            String bannerCode = quotedValue(normalized, "bannercode");
            return rows(selectColumns(filter(borrowRows, "bannercode", bannerCode), "receivedate", "user_cardnumber", "renew"));
        }

        if (lower.startsWith("select * from punishment where user_cardnumber='")) {
            String cardNumber = quotedValue(normalized, "user_cardnumber");
            return rows(filter(punishmentRows, "user_cardnumber", cardNumber));
        }

        if (lower.startsWith("select bookname,bannercode,kindnumber,kindname,positionnumber,publishingcompany,publishtime,putintime,state,introduction from book where bannercode='")) {
            String bannerCode = quotedValue(normalized, "bannercode");
            return rows(selectColumns(filter(bookRows, "bannercode", bannerCode), "bookname", "bannercode", "kindnumber", "kindname", "positionnumber", "publishingcompany", "publishtime", "putintime", "state", "introduction"));
        }

        if (lower.startsWith("select bookname,bannercode,kindnumber,kindname,positionnumber,publishingcompany,publishtime,putintime,state,introduction from book where bookname like '")) {
            Matcher matcher = matcher(normalized, "select bookname,bannercode,kindnumber,kindname,positionnumber,publishingcompany,publishtime,putintime,state,introduction from book where bookname like '([^']*)%'" );
            String prefix = matcher.group(1);
            List<LinkedHashMap<String, Object>> matchedRows = new ArrayList<LinkedHashMap<String, Object>>();
            for (LinkedHashMap<String, Object> row : bookRows) {
                String bookName = stringValue(row.get("bookname"));
                if (bookName.startsWith(prefix)) {
                    matchedRows.add(row);
                }
            }
            return rows(selectColumns(matchedRows, "bookname", "bannercode", "kindnumber", "kindname", "positionnumber", "publishingcompany", "publishtime", "putintime", "state", "introduction"));
        }

        if (lower.startsWith("select borrow.user_cardnumber,user_name,bannercode,borrowdate,receivedate from borrow,user")) {
            String cardNumber = quotedValue(normalized, "borrow.user_cardnumber");
            List<ResultRow> resultRows = new ArrayList<ResultRow>();
            for (LinkedHashMap<String, Object> borrowRow : borrowRows) {
                if (!cardNumber.equals(borrowRow.get("user_cardnumber"))) {
                    continue;
                }
                LinkedHashMap<String, Object> userRow = find(userRows, "user_cardnumber", cardNumber);
                if (userRow == null) {
                    continue;
                }
                LinkedHashMap<String, Object> values = new LinkedHashMap<String, Object>();
                values.put("user_cardnumber", borrowRow.get("user_cardnumber"));
                values.put("user_name", userRow.get("user_name"));
                values.put("bannercode", borrowRow.get("bannercode"));
                values.put("borrowdate", borrowRow.get("borrowdate"));
                values.put("receivedate", borrowRow.get("receivedate"));
                resultRows.add(new ResultRow(values, null));
            }
            return new QueryResult(resultRows);
        }

        if (lower.startsWith("select borrow.user_cardnumber,borrow.bannercode,borrowdate,receivedate,user_name,user_office,bookname,publishingcompany from borrow,book,user")) {
            List<ResultRow> resultRows = new ArrayList<ResultRow>();
            for (LinkedHashMap<String, Object> borrowRow : borrowRows) {
                LinkedHashMap<String, Object> userRow = find(userRows, "user_cardnumber", borrowRow.get("user_cardnumber"));
                LinkedHashMap<String, Object> bookRow = find(bookRows, "bannercode", borrowRow.get("bannercode"));
                if (userRow == null || bookRow == null) {
                    continue;
                }
                LinkedHashMap<String, Object> values = new LinkedHashMap<String, Object>();
                values.put("user_cardnumber", borrowRow.get("user_cardnumber"));
                values.put("bannercode", borrowRow.get("bannercode"));
                values.put("borrowdate", borrowRow.get("borrowdate"));
                values.put("receivedate", borrowRow.get("receivedate"));
                values.put("user_name", userRow.get("user_name"));
                values.put("user_office", userRow.get("user_office"));
                values.put("bookname", bookRow.get("bookname"));
                values.put("publishingcompany", bookRow.get("publishingcompany"));
                resultRows.add(new ResultRow(values, null));
            }
            return new QueryResult(resultRows);
        }

        if (lower.startsWith("select bookname,author,publishingcompany,publishtime,price,putintime from book where kindname='")) {
            String kindName = quotedValue(normalized, "kindname");
            List<LinkedHashMap<String, Object>> matchedRows = new ArrayList<LinkedHashMap<String, Object>>();
            for (LinkedHashMap<String, Object> row : bookRows) {
                if (kindName.equals(row.get("kindname"))) {
                    matchedRows.add(row);
                }
            }
            return rows(selectColumns(matchedRows, "bookname", "author", "publishingcompany", "publishtime", "price", "putintime"));
        }

        throw unsupported(normalized);
    }

    synchronized int executeUpdate(String sql, Map<Integer, Object> parameters) throws SQLException {
        String normalized = normalize(sql);
        String lower = normalized.toLowerCase(Locale.ROOT);

        if (lower.startsWith("insert into user ")) {
            userRows.add(row(
                "user_name", parameters.get(Integer.valueOf(1)),
                "user_sex", parameters.get(Integer.valueOf(2)),
                "user_status", parameters.get(Integer.valueOf(3)),
                "user_office", parameters.get(Integer.valueOf(4)),
                "user_cardnumber", parameters.get(Integer.valueOf(5)),
                "user_registerdate", parameters.get(Integer.valueOf(6)),
                "user_canceldate", parameters.get(Integer.valueOf(7)),
                "user_state", NORMAL
            ));
            return 1;
        }

        if (lower.startsWith("insert into book ")) {
            Matcher matcher = matcher(normalized, "insert into book .* values\\(\\?,\\?,\\?,\\?,\\?,\\?,\\?,\\?,\\?,'([^']*)',\\?,\\?\\)");
            String state = matcher.group(1);
            bookRows.add(row(
                "bookname", parameters.get(Integer.valueOf(1)),
                "bannercode", parameters.get(Integer.valueOf(2)),
                "kindnumber", parameters.get(Integer.valueOf(3)),
                "kindname", parameters.get(Integer.valueOf(4)),
                "positionnumber", parameters.get(Integer.valueOf(5)),
                "publishingcompany", parameters.get(Integer.valueOf(6)),
                "publishtime", parameters.get(Integer.valueOf(7)),
                "putintime", parameters.get(Integer.valueOf(8)),
                "price", parameters.get(Integer.valueOf(9)),
                "state", state,
                "introduction", parameters.get(Integer.valueOf(10)),
                "author", parameters.get(Integer.valueOf(11))
            ));
            return 1;
        }

        if (lower.startsWith("insert into borrow(")) {
            Matcher matcher = matcher(normalized, "insert into borrow\\(user_cardnumber,bannercode,borrowdate,receivedate,renew\\) values\\(\\?,\\?,\\?,\\?,'([^']*)'\\)");
            String renew = matcher.group(1);
            borrowRows.add(row(
                "user_cardnumber", parameters.get(Integer.valueOf(1)),
                "bannercode", parameters.get(Integer.valueOf(2)),
                "borrowdate", parameters.get(Integer.valueOf(3)),
                "receivedate", parameters.get(Integer.valueOf(4)),
                "renew", renew
            ));
            return 1;
        }

        if (lower.startsWith("update borrow set receivedate=?")) {
            Matcher matcher = matcher(normalized, "update borrow set receivedate=\\?,renew='([^']*)' where bannercode=\\?");
            String renew = matcher.group(1);
            LinkedHashMap<String, Object> row = find(borrowRows, "bannercode", parameters.get(Integer.valueOf(2)));
            if (row == null) {
                return 0;
            }
            row.put("receivedate", parameters.get(Integer.valueOf(1)));
            row.put("renew", renew);
            return 1;
        }

        if (lower.startsWith("delete from book where bannercode=?")) {
            return removeFirst(bookRows, "bannercode", parameters.get(Integer.valueOf(1)));
        }

        if (lower.startsWith("update book set state='")) {
            Matcher matcher = matcher(normalized, "update book set state='([^']*)' where bannercode='([^']*)'");
            String state = matcher.group(1);
            String bannerCode = matcher.group(2);
            LinkedHashMap<String, Object> row = find(bookRows, "bannercode", bannerCode);
            if (row == null) {
                return 0;
            }
            row.put("state", state);
            return 1;
        }

        if (lower.startsWith("delete from borrow where bannercode='")) {
            String bannerCode = quotedValue(normalized, "bannercode");
            return removeFirst(borrowRows, "bannercode", bannerCode);
        }

        if (lower.startsWith("insert into punishment(user_cardnumber,sum_account)values(")) {
            Matcher matcher = matcher(normalized, "insert into punishment\\(user_cardnumber,sum_account\\)values\\('([^']*)',([0-9.]+)\\)");
            String cardNumber = matcher.group(1);
            BigDecimal amount = money(matcher.group(2));
            punishmentRows.add(row(
                "user_cardnumber", cardNumber,
                "sum_account", amount
            ));
            return 1;
        }

        if (lower.startsWith("update punishment set sum_account=sum_account+")) {
            Matcher matcher = matcher(normalized, "update punishment set sum_account=sum_account\\+([0-9.]+) where user_cardnumber='([^']*)'");
            BigDecimal amount = money(matcher.group(1));
            String cardNumber = matcher.group(2);
            LinkedHashMap<String, Object> row = find(punishmentRows, "user_cardnumber", cardNumber);
            if (row == null) {
                return 0;
            }
            BigDecimal current = (BigDecimal) row.get("sum_account");
            row.put("sum_account", current.add(amount));
            return 1;
        }

        if (lower.startsWith("delete from punishment where user_cardnumber='")) {
            String cardNumber = quotedValue(normalized, "user_cardnumber");
            return removeFirst(punishmentRows, "user_cardnumber", cardNumber);
        }

        if (lower.startsWith("update user set user_state='")) {
            Matcher matcher = matcher(normalized, "update user set user_state='([^']*)' where user_cardnumber='([^']*)'");
            String userState = matcher.group(1);
            String cardNumber = matcher.group(2);
            LinkedHashMap<String, Object> row = find(userRows, "user_cardnumber", cardNumber);
            if (row == null) {
                return 0;
            }
            row.put("user_state", userState);
            return 1;
        }

        if (lower.startsWith("delete from user where user_cardnumber='")) {
            String cardNumber = quotedValue(normalized, "user_cardnumber");
            return removeFirst(userRows, "user_cardnumber", cardNumber);
        }

        throw unsupported(normalized);
    }

    private QueryResult rows(List<LinkedHashMap<String, Object>> sourceRows) {
        List<ResultRow> resultRows = new ArrayList<ResultRow>();
        for (LinkedHashMap<String, Object> sourceRow : sourceRows) {
            resultRows.add(new ResultRow(copy(sourceRow), null));
        }
        return new QueryResult(resultRows);
    }

    private List<LinkedHashMap<String, Object>> filter(List<LinkedHashMap<String, Object>> sourceRows, String firstKey, Object firstValue) {
        List<LinkedHashMap<String, Object>> matchedRows = new ArrayList<LinkedHashMap<String, Object>>();
        for (LinkedHashMap<String, Object> sourceRow : sourceRows) {
            if (equalsValue(sourceRow.get(firstKey), firstValue)) {
                matchedRows.add(sourceRow);
            }
        }
        return matchedRows;
    }

    private List<LinkedHashMap<String, Object>> filter(List<LinkedHashMap<String, Object>> sourceRows, String firstKey, Object firstValue, String secondKey, Object secondValue) {
        List<LinkedHashMap<String, Object>> matchedRows = new ArrayList<LinkedHashMap<String, Object>>();
        for (LinkedHashMap<String, Object> sourceRow : sourceRows) {
            if (equalsValue(sourceRow.get(firstKey), firstValue) && equalsValue(sourceRow.get(secondKey), secondValue)) {
                matchedRows.add(sourceRow);
            }
        }
        return matchedRows;
    }

    private List<LinkedHashMap<String, Object>> selectColumns(List<LinkedHashMap<String, Object>> sourceRows, String... columns) {
        List<LinkedHashMap<String, Object>> projectedRows = new ArrayList<LinkedHashMap<String, Object>>();
        for (LinkedHashMap<String, Object> sourceRow : sourceRows) {
            LinkedHashMap<String, Object> projectedRow = new LinkedHashMap<String, Object>();
            for (String column : columns) {
                projectedRow.put(column, sourceRow.get(column));
            }
            projectedRows.add(projectedRow);
        }
        return projectedRows;
    }

    private LinkedHashMap<String, Object> find(List<LinkedHashMap<String, Object>> sourceRows, String key, Object value) {
        for (LinkedHashMap<String, Object> sourceRow : sourceRows) {
            if (equalsValue(sourceRow.get(key), value)) {
                return sourceRow;
            }
        }
        return null;
    }

    private int removeFirst(List<LinkedHashMap<String, Object>> sourceRows, String key, Object value) {
        for (int index = 0; index < sourceRows.size(); index++) {
            if (equalsValue(sourceRows.get(index).get(key), value)) {
                sourceRows.remove(index);
                return 1;
            }
        }
        return 0;
    }

    private boolean equalsValue(Object currentValue, Object expectedValue) {
        if (currentValue == null && expectedValue == null) {
            return true;
        }
        if (currentValue == null || expectedValue == null) {
            return false;
        }
        return currentValue.toString().equals(expectedValue.toString());
    }

    private String quotedValue(String sql, String columnName) throws SQLException {
        Matcher matcher = matcher(sql, Pattern.quote(columnName) + "='([^']*)'");
        return matcher.group(1);
    }

    private Matcher matcher(String sql, String expression) throws SQLException {
        Pattern pattern = Pattern.compile(expression, Pattern.CASE_INSENSITIVE);
        Matcher matcher = pattern.matcher(sql);
        if (!matcher.find()) {
            throw unsupported(sql);
        }
        return matcher;
    }

    private String normalize(String sql) {
        String normalized = sql.trim().replaceAll("\\s+", " ");
        return normalized.replaceFirst("(?i)^delete \\* from", "delete from");
    }

    private LinkedHashMap<String, Object> row(Object... values) {
        LinkedHashMap<String, Object> row = new LinkedHashMap<String, Object>();
        for (int index = 0; index < values.length; index += 2) {
            row.put(String.valueOf(values[index]), values[index + 1]);
        }
        return row;
    }

    private LinkedHashMap<String, Object> copy(LinkedHashMap<String, Object> sourceRow) {
        return new LinkedHashMap<String, Object>(sourceRow);
    }

    private Date date(String value) {
        return Date.valueOf(value);
    }

    private BigDecimal money(String value) {
        return new BigDecimal(value);
    }

    private String stringValue(Object value) {
        return value == null ? "" : value.toString();
    }

    private SQLException unsupported(String sql) {
        return new SQLException("Unsupported SQL: " + sql);
    }

    interface DeleteAction {
        void delete();
    }

    static final class QueryResult {
        private final List<ResultRow> rows;

        QueryResult(List<ResultRow> rows) {
            this.rows = rows;
        }

        List<ResultRow> getRows() {
            return rows;
        }
    }

    static final class ResultRow {
        private final LinkedHashMap<String, Object> values;
        private final DeleteAction deleteAction;

        ResultRow(LinkedHashMap<String, Object> values, DeleteAction deleteAction) {
            this.values = values;
            this.deleteAction = deleteAction;
        }

        Object value(String columnLabel) {
            return values.get(columnLabel);
        }

        Object value(int columnIndex) throws SQLException {
            if (columnIndex < 1 || columnIndex > values.size()) {
                throw new SQLException("Invalid column index: " + columnIndex);
            }
            int index = 1;
            for (Object value : values.values()) {
                if (index == columnIndex) {
                    return value;
                }
                index++;
            }
            throw new SQLException("Invalid column index: " + columnIndex);
        }

        void delete() throws SQLException {
            if (deleteAction == null) {
                throw new SQLException("Result set is not updatable");
            }
            deleteAction.delete();
        }
    }
}
