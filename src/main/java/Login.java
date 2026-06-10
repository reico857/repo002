import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.sql.*;

public class Login extends JFrame {
    private JLabel userLabel;
    private JLabel passwordLabel;
    private JButton okButton;
    private JButton cancelButton;
    private JTextField userField;
    private JPasswordField passwordField;
    private JFrame frame;
    private Connection connection;
    private PreparedStatement loginStatement;

    public Login() {
        JFrame.setDefaultLookAndFeelDecorated(true);
        frame = new JFrame("Login");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        Container content = frame.getContentPane();
        content.setLayout(new GridLayout(3, 2, 20, 20));

        userLabel = new JLabel("Username:");
        passwordLabel = new JLabel("Password:");
        userField = new JTextField();
        passwordField = new JPasswordField();
        okButton = new JButton("OK");
        cancelButton = new JButton("Cancel");

        ActionHandler actionHandler = new ActionHandler();
        okButton.addActionListener(actionHandler);
        cancelButton.addActionListener(actionHandler);

        content.add(userLabel);
        content.add(userField);
        content.add(passwordLabel);
        content.add(passwordField);
        content.add(okButton);
        content.add(cancelButton);

        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setSize(320, 180);
        frame.addWindowListener(new WindowAdapter() {
            public void windowClosing(WindowEvent event) {
                closeResources();
            }
        });

        initializeDatabase();
        frame.setVisible(true);
    }

    private void initializeDatabase() {
        try {
            Class.forName("sun.jdbc.odbc.JdbcOdbcDriver");
            connection = DriverManager.getConnection("jdbc:odbc:library");
            loginStatement = connection.prepareStatement("select * from login where user_name=? and psw=?");
        } catch (ClassNotFoundException exception) {
            onDatabaseInitFailure(exception);
        } catch (SQLException exception) {
            onDatabaseInitFailure(exception);
        }
    }

    private void onDatabaseInitFailure(Exception exception) {
        okButton.setEnabled(false);
        JOptionPane.showMessageDialog(frame, "Failed to initialize the login data source: " + exception.getMessage());
    }

    private void closeResources() {
        closeQuietly(loginStatement);
        closeQuietly(connection);
        loginStatement = null;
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

    private void openMainFrame(String username) {
        MainFrame mainFrame = new MainFrame();
        if ("guest".equals(username)) {
            mainFrame.menuItem1.setEnabled(false);
            mainFrame.menuItem14.setEnabled(false);
            mainFrame.menuItem3.setEnabled(false);
            mainFrame.menuItem4.setEnabled(false);
            mainFrame.menuItem5.setEnabled(false);
            mainFrame.menuItem6.setEnabled(false);
            mainFrame.menuItem7.setEnabled(false);
            mainFrame.menuItem15.setEnabled(false);
        }
    }

    class ActionHandler implements ActionListener {
        public void actionPerformed(ActionEvent event) {
            Object source = event.getSource();
            if (source == cancelButton) {
                closeResources();
                frame.dispose();
                return;
            }

            if (source != okButton) {
                return;
            }

            String username = userField.getText().trim();
            String password = new String(passwordField.getPassword()).trim();
            if (username.length() == 0) {
                JOptionPane.showMessageDialog(frame, "Username can't be empty.");
                userField.requestFocusInWindow();
                return;
            }
            if (password.length() == 0) {
                JOptionPane.showMessageDialog(frame, "Password can't be empty.");
                passwordField.requestFocusInWindow();
                return;
            }
            if (loginStatement == null) {
                JOptionPane.showMessageDialog(frame, "Login service is unavailable.");
                return;
            }

            ResultSet resultSet = null;
            try {
                loginStatement.clearParameters();
                loginStatement.setString(1, username);
                loginStatement.setString(2, password);
                resultSet = loginStatement.executeQuery();
                if (resultSet.next()) {
                    openMainFrame(resultSet.getString("user_name"));
                    closeResources();
                    frame.dispose();
                } else {
                    JOptionPane.showMessageDialog(frame, "Username or password is incorrect.");
                    passwordField.setText("");
                }
            } catch (SQLException exception) {
                JOptionPane.showMessageDialog(frame, "Login failed: " + exception.getMessage());
            } finally {
                closeQuietly(resultSet);
            }
        }
    }

    public static void main(String[] args) {
        javax.swing.SwingUtilities.invokeLater(new Runnable() {
            public void run() {
                new Login();
            }
        });
    }
}
