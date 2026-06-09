package ChatApp;

import java.sql.*;

public class dbcon {

    private Connection conn;

    public dbcon() {
        try {
            // Load MySQL JDBC driver
            Class.forName("com.mysql.cj.jdbc.Driver");

            // Connect to database
            conn = DriverManager.getConnection(
                    "jdbc:mysql://localhost:3306/chatdb", "root", ""
            );
            System.out.println("✅ DB Connected (Direct Save Mode)");

            // Create necessary tables if they don't exist
            createDatabaseObjects();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ==========================
    // Create tables if not exist
    // ==========================
    private void createDatabaseObjects() {
        try (Statement stmt = conn.createStatement()) {

            // Users table
            stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS users (" +
                            "id INT AUTO_INCREMENT PRIMARY KEY, " +
                            "username VARCHAR(50) NOT NULL UNIQUE, " +
                            "join_code VARCHAR(20), " +
                            "joined_at DATETIME DEFAULT CURRENT_TIMESTAMP" +
                            ")"
            );

            // Chat archive table
            stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS chat_archive (" +
                            "id INT AUTO_INCREMENT PRIMARY KEY, " +
                            "username VARCHAR(50) NOT NULL, " +
                            "message TEXT, " +
                            "time DATETIME DEFAULT CURRENT_TIMESTAMP" +
                            ")"
            );

            System.out.println("Tables ready or already exist.");
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // ==========================
    // Save user (insert or update)
    // ==========================
    public void saveUser(String username, String code) {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO users(username, join_code, joined_at) VALUES (?, ?, CURRENT_TIMESTAMP) " +
                        "ON DUPLICATE KEY UPDATE join_code = VALUES(join_code), joined_at = CURRENT_TIMESTAMP"
        )) {
            ps.setString(1, username);
            ps.setString(2, code);
            ps.executeUpdate();
            System.out.println("User saved/updated: " + username);
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // ==========================
    // Save chat message immediately
    // ==========================
    public void saveMessage(String username, String message) {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO chat_archive(username, message, time) VALUES (?, ?, CURRENT_TIMESTAMP)"
        )) {
            ps.setString(1, username);
            ps.setString(2, message);
            ps.executeUpdate();
            System.out.println("Message saved: [" + username + "] " + message);
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // ==========================
    // Delete messages older than X minutes (optional)
    // ==========================
    public void deleteOldMessages(int minutes) {
        try (PreparedStatement ps = conn.prepareStatement(
                "DELETE FROM chat_archive WHERE time < NOW() - INTERVAL ? MINUTE"
        )) {
            ps.setInt(1, minutes);
            int deleted = ps.executeUpdate();
            System.out.println("Deleted " + deleted + " old messages.");
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}
