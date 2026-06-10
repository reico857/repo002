import javax.swing.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.sql.*;

public class NewBookReport implements ActionListener {
    private JRadioButton weekButton;
    private JRadioButton monthButton;
    private JRadioButton quarterButton;
    private JComboBox kindBox;
    private JFrame frame;
    private String[] columnNames = {"Book", "Author", "Publisher", "Publish Time", "Price"};
    private Object[][] rowData = new Object[1000][5];
    private JTable table;
    private JButton queryButton;
    private Statement statement;
    private Connection connection;

    public NewBookReport() {
        JFrame.setDefaultLookAndFeelDecorated(true);
        frame = new JFrame("New Book Report");
        Container content = frame.getContentPane();
        weekButton = new JRadioButton("Within 7 Days");
        monthButton = new JRadioButton("Within 30 Days");
        quarterButton = new JRadioButton("Within 90 Days");
        weekButton.setSelected(true);
        ButtonGroup group = new ButtonGroup();
        group.add(weekButton);
        group.add(monthButton);
        group.add(quarterButton);

        queryButton = new JButton("Query");
        queryButton.addActionListener(this);
        JLabel label = new JLabel("Category:");
        String[] kindNames = {"����˼�������塢ë��˼��", "�ۺ���ͼ��", "��ѧ", "����ѧ����",
            "���Ρ�����", "����", "����", "�Ļ�����ѧ������������", "��������", "��ѧ", "����ѧ�������ѧ",
            "�����ѧ", "ҽҩ������", "ũҵ��ѧ", "��ҵ����", "����", "��ʷ������", "������", "��Ȼ��ѧ����",
            "������ѧ", "���պ���", "��ͨ"};
        kindBox = new JComboBox(kindNames);
        JPanel panel = new JPanel();
        panel.setLayout(new GridLayout(2, 3, 10, 10));
        panel.add(weekButton);
        panel.add(monthButton);
        panel.add(quarterButton);
        panel.add(label);
        panel.add(kindBox);
        panel.add(queryButton);
        content.add(panel, BorderLayout.NORTH);

        table = new JTable(rowData, columnNames);
        table.setRowHeight(30);
        table.setRequestFocusEnabled(false);
        table.setPreferredScrollableViewportSize(new Dimension(500, 60));
        JScrollPane scrollPane = new JScrollPane(table);
        content.add(scrollPane, BorderLayout.CENTER);
        frame.pack();
        frame.setVisible(true);

        try {
            Class.forName("sun.jdbc.odbc.JdbcOdbcDriver");
            connection = DriverManager.getConnection("jdbc:odbc:library");
            statement = connection.createStatement();
        } catch (ClassNotFoundException exception) {
            JOptionPane.showMessageDialog(frame, "Driver initialization failed: " + exception.getMessage());
            queryButton.setEnabled(false);
        } catch (SQLException exception) {
            JOptionPane.showMessageDialog(frame, "Database initialization failed: " + exception.getMessage());
            queryButton.setEnabled(false);
        }
    }

    public void actionPerformed(ActionEvent event) {
        if (event.getSource() != queryButton) {
            return;
        }

        Object selectedKind = kindBox.getSelectedItem();
        if (selectedKind == null) {
            JOptionPane.showMessageDialog(frame, "Category can't be empty.");
            return;
        }

        int matchedCount = 0;
        java.util.Date threshold = new java.util.Date();
        if (weekButton.isSelected()) {
            threshold.setDate(threshold.getDate() - 7);
        }
        if (monthButton.isSelected()) {
            threshold.setDate(threshold.getDate() - 30);
        }
        if (quarterButton.isSelected()) {
            threshold.setDate(threshold.getDate() - 90);
        }

        clearRows();
        String sql = "select bookname,author,publishingcompany,publishtime,price,putintime from book where kindname='" + selectedKind + "'";
        try {
            ResultSet resultSet = statement.executeQuery(sql);
            try {
                while (resultSet.next()) {
                    java.util.Date putInTime = resultSet.getDate("putintime");
                    if (!putInTime.after(threshold)) {
                        continue;
                    }
                    if (matchedCount < rowData.length) {
                        rowData[matchedCount][0] = resultSet.getString("bookname");
                        rowData[matchedCount][1] = resultSet.getString("author");
                        rowData[matchedCount][2] = resultSet.getString("publishingcompany");
                        rowData[matchedCount][3] = resultSet.getDate("publishtime");
                        rowData[matchedCount][4] = resultSet.getBigDecimal("price", 2);
                    }
                    matchedCount++;
                }
            } finally {
                resultSet.close();
            }
            table.repaint();
            JOptionPane.showMessageDialog(frame, "Matched records: " + matchedCount);
        } catch (SQLException exception) {
            JOptionPane.showMessageDialog(frame, "Query failed: " + exception.getMessage());
        }
    }

    private void clearRows() {
        for (int rowIndex = 0; rowIndex < rowData.length; rowIndex++) {
            for (int columnIndex = 0; columnIndex < rowData[rowIndex].length; columnIndex++) {
                rowData[rowIndex][columnIndex] = null;
            }
        }
    }

    public static void main(String[] args) {
        new NewBookReport();
    }
}
