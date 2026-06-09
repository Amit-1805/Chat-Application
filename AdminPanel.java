package ChatApp;

import javax.swing.*;
import java.awt.*;
import java.io.*;
import java.net.Socket;
import java.sql.*;

public class AdminPanel extends JFrame {

    // ================= LOGIN =================
    JTextField adminUserField;
    JPasswordField adminPassField;
    JButton loginBtn;

    // ================= MAIN UI ===============
    JTextField portField, codeField;
    JButton saveBtn, refreshBtn, kickBtn;
    JList<String> userList;
    DefaultListModel<String> listModel;

    Socket adminSocket;
    BufferedReader in;
    PrintWriter out;

    CardLayout card = new CardLayout();
    JPanel root = new JPanel(card);

    String adminUsername;
    String adminPassword;

    // =========================================
    public AdminPanel() {
        setTitle("Chat Server Admin Panel");
        setSize(500, 420);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        root.add(loginPanel(), "LOGIN");
        root.add(mainPanel(), "MAIN");

        add(root);
        card.show(root, "LOGIN");

        setVisible(true);
    }

    // ================= LOGIN PANEL =================
    JPanel loginPanel() {
        JPanel p = new JPanel(new GridLayout(4, 2, 10, 10));
        p.setBorder(BorderFactory.createEmptyBorder(30, 30, 30, 30));

        p.add(new JLabel("Admin Username:"));
        adminUserField = new JTextField();
        p.add(adminUserField);

        p.add(new JLabel("Admin Password:"));
        adminPassField = new JPasswordField();
        p.add(adminPassField);

        loginBtn = new JButton("Login");
        p.add(new JLabel());
        p.add(loginBtn);

        loginBtn.addActionListener(e -> adminLogin());

        return p;
    }

    // ================= MAIN PANEL =================
    JPanel mainPanel() {

        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // ---------- CONFIG ----------
        JPanel config = new JPanel(new GridLayout(3, 2, 10, 10));
        config.setBorder(BorderFactory.createTitledBorder("Server Configuration"));

        config.add(new JLabel("Server Port:"));
        portField = new JTextField();
        config.add(portField);

        config.add(new JLabel("Join Code:"));
        codeField = new JTextField();
        config.add(codeField);

        saveBtn = new JButton("Save & Restart Server");
        config.add(new JLabel());
        config.add(saveBtn);

        saveBtn.addActionListener(e -> saveConfigAndRestart());

        // ---------- USERS ----------
        JPanel users = new JPanel(new BorderLayout(5, 5));
        users.setBorder(BorderFactory.createTitledBorder("Connected Users"));

        listModel = new DefaultListModel<>();
        userList = new JList<>(listModel);
        users.add(new JScrollPane(userList), BorderLayout.CENTER);

        JPanel btns = new JPanel();
        refreshBtn = new JButton("Refresh");
        kickBtn = new JButton("Kick User");

        btns.add(refreshBtn);
        btns.add(kickBtn);

        users.add(btns, BorderLayout.SOUTH);

        refreshBtn.addActionListener(e -> loadUsers());
        kickBtn.addActionListener(e -> kickUser());

        panel.add(config, BorderLayout.NORTH);
        panel.add(users, BorderLayout.CENTER);

        return panel;
    }

    // ================= ADMIN LOGIN =================
    void adminLogin() {
        adminUsername = adminUserField.getText().trim();
        adminPassword = new String(adminPassField.getPassword()).trim();

        try (Connection con = DB.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     "SELECT * FROM admin_users WHERE username=? AND password=?")) {

            ps.setString(1, adminUsername);
            ps.setString(2, adminPassword);

            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                loadConfig();
                connectToServer(); // 🔥 CONNECT AFTER DB VERIFY
                card.show(root, "MAIN");
            } else {
                JOptionPane.showMessageDialog(this, "Invalid admin login");
            }

        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, e.getMessage());
        }
    }

    // ================= LOAD CONFIG =================
    void loadConfig() {
        try (Connection con = DB.getConnection();
             Statement st = con.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT * FROM server_config WHERE id=1")) {

            if (rs.next()) {
                portField.setText(rs.getString("server_port"));
                codeField.setText(rs.getString("join_code"));
            }

        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, e.getMessage());
        }
    }

    // ================= CONNECT TO SERVER =================
    void connectToServer() {
        try {
            adminSocket = new Socket("localhost",
                    Integer.parseInt(portField.getText().trim()));

            in = new BufferedReader(
                    new InputStreamReader(adminSocket.getInputStream()));
            out = new PrintWriter(adminSocket.getOutputStream(), true);

            // 🔥 SEND FULL ADMIN AUTH DATA
            out.println("ADMIN");
            out.println(adminUsername);
            out.println(adminPassword);

            String response = in.readLine();

            if (!"ADMIN_OK".equals(response)) {
                JOptionPane.showMessageDialog(this,
                        "Server rejected admin login");
                return;
            }

        } catch (Exception e) {
            JOptionPane.showMessageDialog(this,
                    "Cannot connect to server");
        }
    }

    // ================= SAVE + RESTART =================
    void saveConfigAndRestart() {
        try (Connection con = DB.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     "UPDATE server_config SET server_port=?, join_code=? WHERE id=1")) {

            ps.setInt(1, Integer.parseInt(portField.getText().trim()));
            ps.setString(2, codeField.getText().trim());
            ps.executeUpdate();

            JOptionPane.showMessageDialog(this,
                    "Config saved. Server will restart.");

            restartServer();

        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, e.getMessage());
        }
    }

    // ================= SERVER RESTART =================
    void restartServer() {
        try {
            String javaBin = System.getProperty("java.home") + "/bin/java";
            String classPath = System.getProperty("java.class.path");

            ProcessBuilder pb = new ProcessBuilder(
                    javaBin, "-cp", classPath, "ChatApp.ChatServer"
            );
            pb.start();

            System.exit(0);

        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, e.getMessage());
        }
    }

    // ================= LOAD USERS =================
    void loadUsers() {
        try {
            out.println("ADMIN_USERS");

            listModel.clear();

            String line;
            while (!(line = in.readLine()).equals("END")) {
                listModel.addElement(line);
            }

        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, e.getMessage());
        }
    }

    // ================= KICK USER =================
    void kickUser() {
        String user = userList.getSelectedValue();

        if (user == null) {
            JOptionPane.showMessageDialog(this, "Select user first");
            return;
        }

        out.println("KICK:" + user);
        loadUsers();
    }

    // ================= MAIN =================
    public static void main(String[] args) {
        SwingUtilities.invokeLater(AdminPanel::new);
    }
}