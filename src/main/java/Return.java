import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.sql.*;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public class Return implements ActionListener {
    private JButton confirmButton;
    private JButton exitButton;
    private JTextField bannerCodeField;
    private Connection connection;
    private Statement statement;
    private JFrame frame;

    public Return() {
        JFrame.setDefaultLookAndFeelDecorated(true);
        frame = new JFrame("Return Book");
        Container content = frame.getContentPane();

        JLabel label = new JLabel("Banner Code:");
        confirmButton = new JButton("OK");
        exitButton = new JButton("Exit");
        bannerCodeField = new JTextField();
        confirmButton.addActionListener(this);
        exitButton.addActionListener(this);

        GridBagLayout layout = new GridBagLayout();
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.fill = GridBagConstraints.BOTH;
        constraints.weightx = 10.0;
        constraints.weighty = 10.0;
        content.setLayout(layout);

        constraints.gridx = 0;
        constraints.gridy = 0;
        constraints.gridwidth = 1;
        constraints.gridheight = 1;
        constraints.weightx = 4;
        constraints.insets = new Insets(10, 10, 0, 0);
        layout.setConstraints(label, constraints);
        content.add(label);

        constraints.gridx = 1;
        constraints.weightx = 6;
        constraints.insets = new Insets(10, 10, 0, 10);
        layout.setConstraints(bannerCodeField, constraints);
        content.add(bannerCodeField);

        constraints.gridx = 0;
        constraints.gridy = 1;
        constraints.weightx = 5;
        constraints.insets = new Insets(30, 20, 20, 20);
        layout.setConstraints(confirmButton, constraints);
        content.add(confirmButton);

        constraints.gridx = 1;
        constraints.weightx = 5;
        constraints.insets = new Insets(30, 35, 20, 35);
        layout.setConstraints(exitButton, constraints);
        content.add(exitButton);

        frame.setBounds(100, 100, 420, 160);
        frame.setResizable(true);
        frame.addWindowListener(new WindowAdapter() {
            public void windowClosing(WindowEvent event) {
                closeResources();
            }
        });
        frame.setVisible(true);

        try {
            Class.forName("sun.jdbc.odbc.JdbcOdbcDriver");
            connection = DriverManager.getConnection("jdbc:odbc:library");
            statement = connection.createStatement();
        } catch (ClassNotFoundException exception) {
            JOptionPane.showMessageDialog(frame, "Driver initialization failed: " + exception.getMessage());
            confirmButton.setEnabled(false);
        } catch (SQLException exception) {
            JOptionPane.showMessageDialog(frame, "Database initialization failed: " + exception.getMessage());
            confirmButton.setEnabled(false);
        }
    }

    public void actionPerformed(ActionEvent event) {
        Object source = event.getSource();
        if (source == exitButton) {
            closeResources();
            frame.dispose();
            return;
        }

        if (source != confirmButton) {
            return;
        }

        String bannerCode = bannerCodeField.getText().trim();
        if (bannerCode.length() == 0) {
            JOptionPane.showMessageDialog(frame, "Banner code can't be empty.");
            return;
        }
        if (statement == null) {
            JOptionPane.showMessageDialog(frame, "Return service is unavailable.");
            return;
        }

        try {
            String querySql = "select receivedate,user_cardnumber from borrow where bannercode='" + bannerCode + "'";
            ResultSet borrowResult = statement.executeQuery(querySql);
            try {
                if (!borrowResult.next()) {
                    JOptionPane.showMessageDialog(frame, "Borrow record was not found.");
                    return;
                }

                Date receiveDate = borrowResult.getDate("receivedate");
                String cardNumber = borrowResult.getString("user_cardnumber");
                float fine = calculateFine(receiveDate);
                if (fine > 0) {
                    upsertPunishment(cardNumber, fine);
                }
            } finally {
                borrowResult.close();
            }

            int removed = statement.executeUpdate("delete from borrow where bannercode='" + bannerCode + "'");
            if (removed > 0) {
                statement.executeUpdate("update book set state='�ڼ�' where bannercode='" + bannerCode + "'");
                JOptionPane.showMessageDialog(frame, "Return completed.");
            }
            bannerCodeField.setText("");
        } catch (SQLException exception) {
            JOptionPane.showMessageDialog(frame, "Return failed: " + exception.getMessage());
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
        closeQuietly(statement);
        closeQuietly(connection);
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
        new Return();
    }
}
