package ChatApp;

import java.io.*;
import java.net.*;
import java.sql.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.Date;

public class ChatServer {

    // ================== CONFIG FROM DB ==================
    public static int SERVER_PORT;
    public static String JOIN_CODE;
    public static final String FILE_DIR = "server_files";
    // ====================================================

    public static final Set<ClientHandler> clients =
            Collections.synchronizedSet(new HashSet<>());

    // ================== MAIN ==================
    public static void main(String[] args) {

        loadConfigFromDB();
        new File(FILE_DIR).mkdirs();

        System.out.println("=================================");
        System.out.println(" Chat Server Started ");
        System.out.println(" Port      : " + SERVER_PORT);
        System.out.println(" Join Code : " + JOIN_CODE);
        System.out.println("=================================");

        try (ServerSocket serverSocket = new ServerSocket(SERVER_PORT)) {
            while (true) {
                Socket socket = serverSocket.accept();
                new ClientHandler(socket).start();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ================= LOAD CONFIG =================
    static void loadConfigFromDB() {
        try (Connection con = DB.getConnection();
             Statement st = con.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT server_port, join_code FROM server_config WHERE id=1")) {

            if (rs.next()) {
                SERVER_PORT = rs.getInt("server_port");
                JOIN_CODE = rs.getString("join_code");
            }

        } catch (Exception e) {
            throw new RuntimeException("Cannot load server config", e);
        }
    }

    // =====================================================
    static class ClientHandler extends Thread {

        Socket socket;
        InputStream is;
        BufferedReader in;
        PrintWriter out;
        DataInputStream dataIn;

        String username;
        boolean isAdmin = false;

        ClientHandler(Socket socket) {
            this.socket = socket;
        }

        public void run() {

            try {
                is = socket.getInputStream();
                in = new BufferedReader(new InputStreamReader(is));
                dataIn = new DataInputStream(is);
                out = new PrintWriter(socket.getOutputStream(), true);

                // ================= FIRST MESSAGE =================
                String first = in.readLine();

                // -------- ADMIN CONNECTION --------
                if ("ADMIN".equals(first)) {

                    isAdmin = true;

                    String adminUser = in.readLine();
                    String adminPass = in.readLine();

                    if (!checkAdmin(adminUser, adminPass)) {
                        out.println("ADMIN_FAIL");
                        socket.close();
                        return;
                    }

                    out.println("ADMIN_OK");
                    handleAdmin();
                    return;
                }

                // -------- NORMAL USER LOGIN --------
                String name = first;
                String code = in.readLine();

                if (name == null || code == null || !JOIN_CODE.equals(code)) {
                    out.println("JOIN_FAIL");
                    socket.close();
                    return;
                }

                synchronized (clients) {
                    for (ClientHandler c : clients) {
                        if (name.equalsIgnoreCase(c.username)) {
                            out.println("USERNAME_TAKEN");
                            socket.close();
                            return;
                        }
                    }
                }

                username = name;
                out.println("JOIN_OK");
                clients.add(this);

                // ✅ FIXED USER STORE (MAIN CHANGE)
                saveUserIfNotExists(username, code);

                addUserToConnected(username);

                broadcast("🟢 " + username + " joined");

                saveChat(username, "joined");

                sendUserList();

                // ================= MESSAGE LOOP =================
                String msg;
                while ((msg = in.readLine()) != null) {

                    if (msg.startsWith("DRAW:")) {
                        broadcastDraw(msg);
                        continue;
                    }

                    if (msg.startsWith("FILE:")) {
                        receiveFile(msg);
                        continue;
                    }

                    String time =
                            new SimpleDateFormat("HH:mm")
                                    .format(new Date());

                    String formatted =
                            "[" + time + "] " + username + ": " + msg;

                    broadcast(formatted);

                    saveChat(username, msg);
                }

            } catch (Exception e) {
                e.printStackTrace();
            } finally {
                if (!isAdmin) disconnect();
            }
        }

        // ================= ADMIN HANDLER =================
        void handleAdmin() {
            try {
                String cmd;

                while ((cmd = in.readLine()) != null) {

                    if (cmd.equals("ADMIN_USERS")) {
                        synchronized (clients) {
                            for (ClientHandler c : clients) {
                                if (c.username != null)
                                    out.println(c.username);
                            }
                        }
                        out.println("END");
                    }

                    else if (cmd.startsWith("KICK:")) {
                        String user = cmd.substring(5);
                        kickUser(user);
                    }
                }

            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        // ================= RECEIVE FILE =================
        void receiveFile(String header) throws Exception {

            String meta = header.substring(5);
            String[] p = meta.split("\\|");

            File f = new File(FILE_DIR,
                    System.currentTimeMillis() + "_" + p[0]);

            FileOutputStream fos = new FileOutputStream(f);

            long size = Long.parseLong(p[1]);
            byte[] buf = new byte[4096];

            while (size > 0) {
                int r = dataIn.read(buf, 0,
                        (int) Math.min(buf.length, size));
                if (r == -1) break;
                fos.write(buf, 0, r);
                size -= r;
            }

            fos.close();

            broadcast("📁 " + username +
                    " shared file: " + f.getName());

            saveChat(username, "shared file " + f.getName());
        }

        // ================= DISCONNECT =================
        void disconnect() {
            try {
                clients.remove(this);
                if (username != null) {
                    removeUserFromConnected(username);

                    broadcast("🔴 " + username + " left");

                    saveChat(username, "left");

                    sendUserList();
                }
                socket.close();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    // ================= USER STORE FIX =================
    static void saveUserIfNotExists(String user, String joinCode) {

        try (Connection con = DB.getConnection()) {

            PreparedStatement check = con.prepareStatement(
                    "SELECT * FROM users WHERE username=?"
            );
            check.setString(1, user);

            ResultSet rs = check.executeQuery();

            if (!rs.next()) {

                PreparedStatement insert = con.prepareStatement(
                        "INSERT INTO users(username, join_code, joined_at) VALUES (?, ?, NOW())"
                );

                insert.setString(1, user);
                insert.setString(2, joinCode);

                insert.executeUpdate();

                System.out.println("✅ User stored: " + user);
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ================= CONNECTED USERS =================
    static void addUserToConnected(String user) {
        try (Connection con = DB.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     "INSERT IGNORE INTO connected_users VALUES (?)")) {
            ps.setString(1, user);
            ps.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    static void removeUserFromConnected(String user) {
        try (Connection con = DB.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     "DELETE FROM connected_users WHERE username=?")) {
            ps.setString(1, user);
            ps.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ================= KICK USER =================
    static void kickUser(String user) {
        synchronized (clients) {
            for (ClientHandler c : clients) {
                if (user.equals(c.username)) {
                    c.out.println("KICKED");
                    try {
                        c.socket.close();
                    } catch (Exception ignored) {}
                    break;
                }
            }
        }
    }

    // ================= BROADCAST =================
    static void broadcast(String msg) {
        synchronized (clients) {
            for (ClientHandler c : clients)
                if (!c.isAdmin)
                    c.out.println(msg);
        }
    }

    static void broadcastDraw(String d) {
        synchronized (clients) {
            for (ClientHandler c : clients)
                if (!c.isAdmin)
                    c.out.println(d);
        }
    }

    static void sendUserList() {
        StringBuilder sb = new StringBuilder("USERLIST:");
        synchronized (clients) {
            for (ClientHandler c : clients)
                if (c.username != null)
                    sb.append(c.username).append(",");
            for (ClientHandler c : clients)
                if (!c.isAdmin)
                    c.out.println(sb.toString());
        }
    }

    // ================= SAVE CHAT =================
    static void saveChat(String user, String message) {

        try (Connection con = DB.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     "INSERT INTO chat_archive(username,message,time) VALUES (?,?,NOW())")) {

            ps.setString(1, user);
            ps.setString(2, message);

            ps.executeUpdate();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ================= ADMIN AUTH =================
    static boolean checkAdmin(String user, String pass) {

        try (Connection con = DB.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     "SELECT * FROM admin_users WHERE username=? AND password=?")) {

            ps.setString(1, user);
            ps.setString(2, pass);

            ResultSet rs = ps.executeQuery();

            return rs.next();

        } catch (Exception e) {
            e.printStackTrace();
        }

        return false;
    }
}