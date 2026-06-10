import javax.swing.SwingUtilities;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;
import sun.jdbc.odbc.JdbcOdbcDriver;

public class Library {
    private static final String NORMAL = "\u6B63\u5E38";
    private static final String ON_SHELF = "\u5728\u67B6";
    private static final String BORROWED = "\u79BB\u67B6";
    private static final String RENEWED = "\u662F";
    private static final String NOT_RENEWED = "\u5426";
    private static final String COMPUTER = "\u8BA1\u7B97\u673A";

    public static void main(String[] args) {
        if (args.length > 0 && "--verify".equalsIgnoreCase(args[0])) {
            runVerification();
            return;
        }

        SwingUtilities.invokeLater(new Runnable() {
            public void run() {
                new Login();
            }
        });
    }

    private static void runVerification() {
        try {
            JdbcOdbcDriver.resetDatabase();
            Class.forName("sun.jdbc.odbc.JdbcOdbcDriver");

            try (Connection connection = DriverManager.getConnection("jdbc:odbc:library")) {
                verifyAdminLogin(connection);
                verifyGuestLogin(connection);
                verifyRegistration(connection);
                verifyInventory(connection);
                verifyBorrowAndRenew(connection);
                verifyPenaltyAndReturn(connection);
                verifyQueryFlows(connection);
                verifyCleanup(connection);
            }

            System.out.println("VERIFICATION_OK");
        } catch (Exception exception) {
            exception.printStackTrace();
            System.exit(1);
        }
    }

    private static void verifyAdminLogin(Connection connection) throws Exception {
        try (PreparedStatement statement = connection.prepareStatement("select * from login where user_name=? and psw=?")) {
            statement.setString(1, "admin");
            statement.setString(2, "admin");
            try (ResultSet resultSet = statement.executeQuery()) {
                require(resultSet.next(), "admin login query failed");
                require("admin".equals(resultSet.getString("user_name")), "admin login user mismatch");
            }
        }
    }

    private static void verifyGuestLogin(Connection connection) throws Exception {
        try (PreparedStatement statement = connection.prepareStatement("select * from login where user_name=? and psw=?")) {
            statement.setString(1, "guest");
            statement.setString(2, "guest");
            try (ResultSet resultSet = statement.executeQuery()) {
                require(resultSet.next(), "guest login query failed");
                require("guest".equals(resultSet.getString("user_name")), "guest login user mismatch");
            }
        }
    }

    private static void verifyRegistration(Connection connection) throws Exception {
        try (PreparedStatement statement = connection.prepareStatement(
            "insert into user (user_name,user_sex,user_status,user_office,user_cardnumber,user_registerdate,user_canceldate,user_state) values(?,?,?,?,?,?,?,'" + NORMAL + "')")) {
            statement.setString(1, "QUALITY_USER");
            statement.setString(2, "M");
            statement.setString(3, "STUDENT");
            statement.setString(4, "SE_DEPT");
            statement.setString(5, "T9001");
            statement.setDate(6, Date.valueOf(LocalDate.of(2026, 1, 1)));
            statement.setDate(7, Date.valueOf(LocalDate.of(2030, 1, 1)));
            require(statement.executeUpdate() == 1, "user insert failed");
        }

        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("select * from user where user_cardnumber='T9001'")) {
            require(resultSet.next(), "user lookup failed");
            require(NORMAL.equals(resultSet.getString("user_state")), "user state mismatch");
        }
    }

    private static void verifyInventory(Connection connection) throws Exception {
        try (PreparedStatement statement = connection.prepareStatement(
            "insert into book (bookname,bannercode,kindnumber,kindname,positionnumber,publishingcompany,publishtime,putintime,price,state,introduction,author) values(?,?,?,?,?,?,?,?,?,'" + ON_SHELF + "',?,?)")) {
            statement.setString(1, "Repo Quality Handbook");
            statement.setString(2, "BK9001");
            statement.setString(3, "TP312");
            statement.setString(4, COMPUTER);
            statement.setString(5, "A-09-01");
            statement.setString(6, "Sample Press");
            statement.setDate(7, Date.valueOf(LocalDate.of(2025, 6, 1)));
            statement.setDate(8, Date.valueOf(LocalDate.of(2026, 6, 1)));
            statement.setBigDecimal(9, new BigDecimal("88.00"));
            statement.setString(10, "verify inventory flow");
            statement.setString(11, "Repo Assistant");
            require(statement.executeUpdate() == 1, "book insert failed");
        }

        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("select state from book where bannercode='BK9001'")) {
            require(resultSet.next(), "book state query failed");
            require(ON_SHELF.equals(resultSet.getString("state")), "book state mismatch");
        }
    }

    private static void verifyBorrowAndRenew(Connection connection) throws Exception {
        try (PreparedStatement statement = connection.prepareStatement(
            "insert into borrow(user_cardnumber,bannercode,borrowdate,receivedate,renew) values(?,?,?,?,'" + NOT_RENEWED + "')")) {
            statement.setString(1, "T9001");
            statement.setString(2, "BK9001");
            statement.setDate(3, Date.valueOf(LocalDate.of(2026, 6, 1)));
            statement.setDate(4, Date.valueOf(LocalDate.of(2026, 6, 20)));
            require(statement.executeUpdate() == 1, "borrow insert failed");
        }

        try (Statement statement = connection.createStatement()) {
            require(statement.executeUpdate("update book set state='" + BORROWED + "' where bannercode='BK9001'") == 1, "book borrow state update failed");
        }

        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("select borrow.user_cardnumber,user_name,bannercode,borrowdate,receivedate from borrow,user where borrow.user_cardnumber=user.user_cardnumber and borrow.user_cardnumber='T9001'")) {
            require(resultSet.next(), "borrow join query failed");
            require("QUALITY_USER".equals(resultSet.getString("user_name")), "borrow join user mismatch");
        }

        try (PreparedStatement statement = connection.prepareStatement("update borrow set receivedate=?,renew='" + RENEWED + "' where bannercode=? ")) {
            statement.setDate(1, Date.valueOf(LocalDate.of(2026, 6, 27)));
            statement.setString(2, "BK9001");
            require(statement.executeUpdate() == 1, "renew update failed");
        }

        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("select receivedate,user_cardnumber,renew from borrow where bannercode='BK9001'")) {
            require(resultSet.next(), "renew result query failed");
            require(RENEWED.equals(resultSet.getString("renew")), "renew flag mismatch");
        }
    }

    private static void verifyPenaltyAndReturn(Connection connection) throws Exception {
        try (Statement statement = connection.createStatement()) {
            require(statement.executeUpdate("insert into punishment(user_cardnumber,sum_account)values('T9001',1.5)") == 1, "punishment insert failed");
            require(statement.executeUpdate("update punishment set sum_account=sum_account+2.5 where user_cardnumber='T9001'") == 1, "punishment update failed");
        }

        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("select sum_account from punishment where user_cardnumber='T9001'")) {
            require(resultSet.next(), "punishment query failed");
            require(new BigDecimal("4.0").compareTo(resultSet.getBigDecimal("sum_account", 2)) == 0, "punishment total mismatch");
        }

        try (Statement statement = connection.createStatement()) {
            require(statement.executeUpdate("delete from borrow where bannercode='BK9001'") == 1, "borrow cleanup failed");
            require(statement.executeUpdate("update book set state='" + ON_SHELF + "' where bannercode='BK9001'") == 1, "book return state update failed");
            require(statement.executeUpdate("delete from punishment where user_cardnumber='T9001'") == 1, "punishment cleanup failed");
        }

        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("select state from book where bannercode='BK9001'")) {
            require(resultSet.next(), "returned book query failed");
            require(ON_SHELF.equals(resultSet.getString("state")), "returned book state mismatch");
        }
    }

    private static void verifyQueryFlows(Connection connection) throws Exception {
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("select bookname,bannercode,kindnumber,kindname,positionnumber,publishingcompany,publishtime,putintime,state,introduction from book where bookname like 'Java%'")) {
            require(resultSet.next(), "book fuzzy query failed");
            require("Java Core".equals(resultSet.getString("bookname")), "book fuzzy query mismatch");
        }

        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("select borrow.user_cardnumber,borrow.bannercode,borrowdate,receivedate,user_name,user_office,bookname,publishingcompany from borrow,book,user")) {
            require(resultSet.next(), "borrow report query failed");
            require("A1000".equals(resultSet.getString("user_cardnumber")), "borrow report card mismatch");
        }

        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("select bookname,author,publishingcompany,publishtime,price,putintime from book where kindname='" + COMPUTER + "'")) {
            require(resultSet.next(), "new book report query failed");
            require(resultSet.getBigDecimal("price", 2) != null, "new book report price missing");
        }
    }

    private static void verifyCleanup(Connection connection) throws Exception {
        try (PreparedStatement statement = connection.prepareStatement("select user_canceldate from user", ResultSet.TYPE_SCROLL_SENSITIVE, ResultSet.CONCUR_UPDATABLE);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                if (Date.valueOf(LocalDate.of(2035, 1, 1)).after(resultSet.getDate("user_canceldate"))) {
                    resultSet.deleteRow();
                }
            }
        }

        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("select * from user where user_cardnumber='T9001'")) {
            require(!resultSet.next(), "expired user cleanup failed");
        }

        try (Statement statement = connection.createStatement()) {
            require(statement.executeUpdate("delete from book where bannercode='BK9001'") == 1, "book cleanup failed");
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }
}
