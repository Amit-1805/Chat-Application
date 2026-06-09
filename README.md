# 💬 Java Chat Application

<div align="center">

![Java](https://img.shields.io/badge/Java-17+-orange)
![MySQL](https://img.shields.io/badge/MySQL-Database-blue)
![Swing](https://img.shields.io/badge/Java-Swing-green)
![Socket Programming](https://img.shields.io/badge/Networking-Socket%20Programming-red)

### 🚀 Real-Time Multi-User Chat System Built with Java, Swing, Socket Programming & MySQL

A desktop-based chat application that enables multiple users to communicate in real time over a network using a client-server architecture.

</div>

---

## ✨ Features

### 👤 User Features
- 🔹 Real-time messaging
- 🔹 Multi-user chat support
- 🔹 Secure join code authentication
- 🔹 Unique username validation
- 🔹 Online users list
- 🔹 File sharing functionality
- 🔹 Collaborative whiteboard/drawing
- 🔹 Join and leave notifications
- 🔹 Chat history storage

### 🛡️ Admin Features
- 🔹 Secure admin login
- 🔹 View connected users
- 🔹 Kick unwanted users
- 🔹 Monitor chat activity
- 🔹 Manage server operations

---

## 📸 Project Highlights

✅ Real-Time Communication

✅ Client-Server Architecture

✅ MySQL Database Integration

✅ File Sharing Support

✅ Whiteboard Collaboration

✅ Multi-Threaded Server

✅ Admin Control Panel

---

## 🏗️ System Architecture

```text
┌───────────────┐
│    Clients    │
└───────┬───────┘
        │
        ▼
┌────────────────────┐
│     Chat Server    │
│ Socket Programming │
└─────────┬──────────┘
          │
          ▼
┌────────────────────┐
│   MySQL Database   │
└────────────────────┘
```

---

## 🛠️ Technologies Used

| Technology | Purpose |
|------------|---------|
| Java | Application Development |
| Java Swing | GUI Design |
| Socket Programming | Network Communication |
| JDBC | Database Connectivity |
| MySQL | Data Storage |
| Multithreading | Handle Multiple Clients |
| File I/O | File Sharing |

---

## 📂 Database Design

### users
Stores registered users.

| Column |
|---------|
| username |
| join_code |
| joined_at |

### connected_users
Stores currently active users.

| Column |
|---------|
| username |

### chat_archive
Stores chat history.

| Column |
|---------|
| username |
| message |
| time |

### admin_users
Stores administrator credentials.

| Column |
|---------|
| username |
| password |

### server_config
Stores server settings.

| Column |
|---------|
| server_port |
| join_code |

---

## 🔄 Application Workflow

1. Server starts and loads configuration from MySQL.
2. User enters username and join code.
3. Server validates the credentials.
4. User joins the chat room.
5. Messages are broadcast to all connected users.
6. Chat history is stored in the database.
7. Files and drawings can be shared.
8. Admin manages users and monitors activity.

---

## 🎯 Learning Outcomes

This project helped develop practical skills in:

- Java Socket Programming
- Client-Server Architecture
- Database Connectivity using JDBC
- Java Swing GUI Development
- Multithreading
- File Handling
- Real-Time Communication Systems
- Database Design & Management

---

## 🚀 Future Enhancements

- 💬 Private Messaging
- 👥 Group Chats
- 🔒 End-to-End Encryption
- 🎙️ Voice Calling
- 🎥 Video Calling
- ☁️ Cloud File Storage
- 😀 Emoji Support
- 📱 Mobile Application Version

---

## 👨‍💻 Author

### Amit Chopade

**BCA Graduate | Java Developer | Software Development Enthusiast**

---

## 📌 Project Information

**Project Name:** Java Chat Application

**Project Type:** Final Year Academic Project

**Domain:** Networking & Real-Time Communication

This project demonstrates the implementation of a complete real-time communication platform using Java, Swing, Socket Programming, JDBC, and MySQL while following industry-standard client-server architecture principles.

⭐ If you like this project, consider giving it a star on GitHub!
