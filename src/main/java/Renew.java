import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public class Renew implements ActionListener {
    private JTextField bannerCodeField;
    private JTextField borrowDateField;
    private JTextField receiveDateField;
    private JLabel fineLabel;
    private JButton payButton;
    private JButton renewButton;
    private JButton exitButton;
    private Connection connection;
    private Statement statement;
    private PreparedStatement renewStatement;
    private JFrame frame;

    public Renew() {
        JFrame.setDefaultLookAndFeelDecorated(true);
        frame = new JFrame("Renew Book");
        Container content = frame.getContentPane();

        content.setLayout(new GridLayout(5, 2, 10, 10));
        JLabel bannerCodeLabel = new JLabel("Banner Code:");
        JLabel borrowDateLabel = new JLabel("Borrow Date:");
        JLabel receiveDateLabel = new JLabel("Receive Date:");
        fineLabel = new JLabel("Fine: 0.00");
        bannerCodeField = new JTextField();
        borrowDateField = new JTextField();
        receiveDateField = new JTextField();
        borrowDateField.addFocusListener(new FocusHandler());
        receiveDateField.addFocusListener(new FocusHandler());
        payButton = new JButton("Pay Fine");
        renewButton = new JButton("Renew");
        exitButton = new JButton("Exit");
        payButton.addActionListener(this);
        renewButton.addActionListener(this);
        exitButton.addActionListener(this);

        content.add(bannerCodeLabel);
        content.add(bannerCodeField);
        content.add(borrowDateLabel);
        content.add(borrowDateField);
        content.add(receiveDateLabel);
        content.add(receiveDateField);
        content.add(fineLabel);
        content.add(payButton);
        content.add(renewButton);
        content.add(exitButton);

        frame.setBounds(100, 100, 420, 280);
        frame.addWindowListener(new WindowAdapter() {
            public void windowClosing(WindowEvent event) {
                closeResources();
            }
        });
        frame.setVisible(true);

        try {
            Class.forName("sun.jdbc.odbc.JdbcOdbcDriver");
            connection = DriverManager.getConnection("jdbc:odbc:library");
            statement = connection.createStatement(ResultSet.TYPE_SCROLL_SENSITIVE, ResultSet.CONCUR_READ_ONLY);
            renewStatement = connection.prepareStatement("update borrow set receivedate=?,renew='��' where bannercode=? ");
        } catch (ClassNotFoundException exception) {
            onDatabaseInitFailure(exception);
        } catch (SQLException exception) {
            onDatabaseInitFailure(exception);
        }
    }

    private void onDatabaseInitFailure(Exception exception) {
        payButton.setEnabled(false);
        renewButton.setEnabled(false);
        JOptionPane.showMessageDialog(frame, "Failed to initialize renew service: " + exception.getMessage());
    }

    class FocusHandler implements FocusListener {
        public void focusGained(FocusEvent event) {
            Object source = event.getSource();
            if (source == borrowDateField) {
                borrowDateField.setText(LocalDate.now().toString());
            }
            if (source == receiveDateField) {
                receiveDateField.setText(LocalDate.now().plusMonths(1).toString());
            }
        }

        public void focusLost(FocusEvent event) {
        }
    }

    public void actionPerformed(ActionEvent event) {
        Object source = event.getSource();
        if (source == exitButton) {
            closeResources();
            frame.dispose();
            return;
        }

        String bannerCode = bannerCodeField.getText().trim();
        String receiveDateText = receiveDateField.getText().trim();
        String querySql = "select receivedate,user_cardnumber,renew from borrow where bannercode='" + bannerCode + "'";

        if (statement == null) {
            JOptionPane.showMessageDialog(frame, "Renew service is unavailable.");
            return;
        }

        try {
            if (source == renewButton) {
                if (bannerCode.length() == 0 || receiveDateText.length() == 0) {
                    JOptionPane.showMessageDialog(frame, "Banner code and receive date are required.");
                    bannerCodeField.setText("");
                    return;
                }

                ResultSet borrowResult = statement.executeQuery(querySql);
                try {
                    if (!borrowResult.next()) {
                        JOptionPane.showMessageDialog(frame, "Borrow record was not found.");
                        bannerCodeField.setText("");
                        return;
                    }

                    Date receiveDate = borrowResult.getDate("receivedate");
                    String cardNumber = borrowResult.getString("user_cardnumber");
                    String renewFlag = borrowResult.getString("renew");
                    if ("��".equals(renewFlag)) {
                        JOptionPane.showMessageDialog(frame, "Each book can only be renewed once.");
                        bannerCodeField.setText("");
                        return;
                    }

                    float fine = calculateFine(receiveDate);
                    if (fine > 0) {
                        upsertPunishment(cardNumber, fine);
                    }

                    renewStatement.setDate(1, Date.valueOf(receiveDateText));
                    renewStatement.setString(2, bannerCode);
                    int updated = renewStatement.executeUpdate();
                    if (updated > 0) {
                        JOptionPane.showMessageDialog(frame, "Renew completed.");
                    }
                    refreshFineLabel(cardNumber);
                } finally {
                    borrowResult.close();
                }
                bannerCodeField.setText("");
                return;
            }

            if (source == payButton) {
                if (bannerCode.length() == 0) {
                    JOptionPane.showMessageDialog(frame, "Banner code can't be empty.");
                    return;
                }

                ResultSet borrowResult = statement.executeQuery(querySql);
                try {
                    if (borrowResult.next()) {
                        String cardNumber = borrowResult.getString("user_cardnumber");
                        int removed = statement.executeUpdate("delete from punishment where user_cardnumber='" + cardNumber + "'");
                        if (removed > 0) {
                            JOptionPane.showMessageDialog(frame, "Fine cleared.");
                        }
                        fineLabel.setText("Fine: 0.00");
                    } else {
                        JOptionPane.showMessageDialog(frame, "Borrow record was not found.");
                    }
                } finally {
                    borrowResult.close();
                }
            }
        } catch (IllegalArgumentException exception) {
            JOptionPane.showMessageDialog(frame, "Receive date must use yyyy-MM-dd format.");
        } catch (SQLException exception) {
            JOptionPane.showMessageDialog(frame, "Renew failed: " + exception.getMessage());
        }
    }

    private void upsertPunishment(String cardNumber, float fine) throws SQLException {
        ResultSet punishmentResult = statement.executeQuery("select * from punishment where user_cardnumber='" + cardNumber + "'");
        try {
            if (!punishmentResult.next()) {
                statement.executeUpdate("insert into punishment(user_cardnumber,sum_account)values('" + cardNumber + "'," + fine + ")");
            } else {
                statement.executeUpdate("update punishment set sum_account=sum_account+" + fine + " where user_cardnumber='" + cardNumber + "'");
            }
        } finally {
            punishmentResult.close();
        }
    }

    private void refreshFineLabel(String cardNumber) throws SQLException {
        ResultSet punishmentResult = statement.executeQuery("select sum_account from punishment where user_cardnumber='" + cardNumber + "'");
        try {
            if (punishmentResult.next()) {
                BigDecimal fine = punishmentResult.getBigDecimal("sum_account", 2);
                fineLabel.setText("Fine: " + fine);
            } else {
                fineLabel.setText("Fine: 0.00");
            }
        } finally {
            punishmentResult.close();
        }
    }

    private float calculateFine(Date receiveDate) {
        if (receiveDate == null) {
            return 0F;
        }
        long overdueDays = ChronoUnit.DAYS.between(receiveDate.toLocalDate(), LocalDate.now());
        if (overdueDays <= 0) {
            return 0F;
        }
        return (float) (overdueDays * 0.1D);
    }

    private void closeResources() {
        closeQuietly(renewStatement);
        closeQuietly(statement);
        closeQuietly(connection);
        renewStatement = null;
        statement = null;
        connection = null;
    }

    private void closeQuietly(AutoCloseable closeable) {
        if (closeable == null) {
            return;
        }
        try {
            closeable.close();
        } catch (Exception ignored) {
        }
    }

    public static void main(String[] args) {
        new Renew();
    }
}
