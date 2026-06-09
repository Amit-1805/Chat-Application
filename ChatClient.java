package ChatApp;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.Socket;
import java.util.Stack;

public class ChatClient {

    Socket socket;
    BufferedReader in;
    PrintWriter out;
    String username = "";

    SketchPanel sketch;
    JLabel drawingLabel;

    JTextArea chatArea;
    DefaultListModel<String> userListModel;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new ChatClient().start());
    }

    public void start() {
        JFrame frame = new JFrame("Wolfee's Chat Application");
        frame.setLayout(new BorderLayout());

        // Title
        JLabel title = new JLabel("Talksy's Chat Application", SwingConstants.CENTER);
        title.setFont(new Font("Segoe UI", Font.BOLD, 26));
        title.setOpaque(true);
        title.setBackground(Color.yellow);
        title.setForeground(Color.RED);
        title.setPreferredSize(new Dimension(400, 50));

        // Chat area
        chatArea = new JTextArea();
        chatArea.setEditable(false);
        JScrollPane chatScroll = new JScrollPane(chatArea);

        // User list
        userListModel = new DefaultListModel<>();
        JList<String> userList = new JList<>(userListModel);
        JScrollPane userScroll = new JScrollPane(userList);
        userScroll.setPreferredSize(new Dimension(200, 200));

        // Sketch panel
        sketch = new SketchPanel();
        drawingLabel = new JLabel("Currently Drawing: ---", SwingConstants.CENTER);
        JPanel sketchContainer = new JPanel(new BorderLayout());
        sketchContainer.add(drawingLabel, BorderLayout.NORTH);
        sketchContainer.add(sketch, BorderLayout.CENTER);
        sketch.setPreferredSize(new Dimension(600, 400));

        // Tools
        JToolBar tools = new JToolBar();
        JButton undoBtn = new JButton("Undo");
        JButton redoBtn = new JButton("Redo");
        JButton eraseBtn = new JButton("Eraser");
        JButton colorBtn = new JButton("Color");
        JLabel strokeLbl = new JLabel("Stroke:");
        JSlider strokeSlider = new JSlider(1, 20, 3);
        


        tools.add(undoBtn); tools.add(redoBtn); tools.add(eraseBtn); tools.add(colorBtn);
        tools.addSeparator(); tools.add(strokeLbl); tools.add(strokeSlider);
        sketchContainer.add(tools, BorderLayout.SOUTH);

        undoBtn.addActionListener(e -> sketch.undo());
        redoBtn.addActionListener(e -> sketch.redo());
        eraseBtn.addActionListener(e -> sketch.setEraserMode());
        colorBtn.addActionListener(e -> {
            Color c = JColorChooser.showDialog(frame, "Pick Color", sketch.drawColor);
            if (c != null) sketch.setColor(c);
        });
        strokeSlider.addChangeListener(e -> sketch.setStrokeSize(strokeSlider.getValue()));

        // Split panes
        JSplitPane rightSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, sketchContainer, userScroll);
        rightSplit.setDividerLocation(300);
        JSplitPane mainSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, chatScroll, rightSplit);
        mainSplit.setDividerLocation(500);

        // Bottom panel (message + buttons)
        JPanel bottomPanel = new JPanel(new BorderLayout());
        JTextField messageField = new JTextField();
        JButton sendBtn = new JButton("Send");
        JButton fileBtn = new JButton("📁 File");

        messageField.setFont(new Font("Segoe UI", Font.PLAIN, 16));

        sendBtn.addActionListener(e -> {
            if (out != null && !messageField.getText().trim().isEmpty()) {
                out.println(messageField.getText().trim());
                messageField.setText("");
            }
        });
        messageField.addActionListener(e -> sendBtn.doClick());

        fileBtn.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser();
            int r = chooser.showOpenDialog(frame);
            if (r == JFileChooser.APPROVE_OPTION) {
                File f = chooser.getSelectedFile();
                chatArea.append("[File selected] " + f.getName() + "\n");
            }
        });

        JPanel rightButtons = new JPanel(new GridLayout(1,2));
        rightButtons.add(sendBtn); rightButtons.add(fileBtn);
        bottomPanel.add(messageField, BorderLayout.CENTER);
        bottomPanel.add(rightButtons, BorderLayout.EAST);

        // Add components to frame
        frame.add(title, BorderLayout.NORTH);
        frame.add(mainSplit, BorderLayout.CENTER);
        frame.add(bottomPanel, BorderLayout.SOUTH);

        frame.setSize(950, 650);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setVisible(true);

        // =======================
        // CONNECT TO SERVER
        // =======================
        try {
            socket = new Socket("127.0.0.1", 1234);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            out = new PrintWriter(socket.getOutputStream(), true);

            // =======================
            // USERNAME VALIDATION LOOP
            // =======================
            boolean joined = false;
            while (!joined) {
                String userInput = JOptionPane.showInputDialog(frame, "Enter a username:");
                if (userInput == null) { socket.close(); return; } // user cancelled
                userInput = userInput.trim();
                if (userInput.isEmpty()) {
                    JOptionPane.showMessageDialog(frame, "Username cannot be empty.");
                    continue;
                }

                String codeInput = JOptionPane.showInputDialog(frame, "Enter join code:");
                if (codeInput == null) { socket.close(); return; }
                codeInput = codeInput.trim();
                if (codeInput.isEmpty()) {
                    JOptionPane.showMessageDialog(frame, "Join code cannot be empty.");
                    continue;
                }

                // Send to server
                out.println(userInput);
                out.println(codeInput);

                String resp = in.readLine();
                if (resp == null) {
                    JOptionPane.showMessageDialog(frame, "Server disconnected.");
                    socket.close();
                    return;
                }

                switch (resp) {
                    case "USERNAME_TAKEN":
                        JOptionPane.showMessageDialog(frame, "Username already taken. Try another.");
                        break;
                    case "JOIN_FAIL":
                        JOptionPane.showMessageDialog(frame, "Wrong join code. Try again.");
                        break;
                    case "JOIN_OK":
                        username = userInput;
                        joined = true;
                        break;
                    default:
                        JOptionPane.showMessageDialog(frame, "Unexpected server response: " + resp);
                        socket.close();
                        return;
                }
            }

            // Set network sender for sketch
            sketch.setNetworkSender(out, username);

            // Start listener thread
            new Thread(this::listenServer).start();

        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(frame, "Could not connect to server: " + e.getMessage());
        }
    }

    void listenServer() {
        try {
            String msg;
            while ((msg = in.readLine()) != null) {
                if (msg.startsWith("USERLIST:")) {
                    updateUsers(msg.substring(9));
                    continue;
                }
                if (msg.startsWith("DRAW:")) {
                    sketch.processNetworkDraw(msg);
                    int pipe = msg.indexOf("|");
                    if (pipe > 5) {
                        String who = msg.substring(5, pipe);
                        drawingLabel.setText("Currently Drawing: " + who);
                    }
                    continue;
                }
                chatArea.append(msg + "\n");
            }
        } catch (Exception e) {
            chatArea.append("Disconnected.\n");
        }
    }

    void updateUsers(String list) {
        SwingUtilities.invokeLater(() -> {
            userListModel.clear();
            for (String u : list.split(",")) if (!u.isEmpty()) userListModel.addElement(u);
        });
    }
}

/* ========================================================================
   SKETCH PANEL
   ======================================================================== */
class SketchPanel extends JPanel {

    BufferedImage canvas;
    Graphics2D g2;

    PrintWriter networkOut;
    String networkUser = "";

    Color drawColor = Color.BLACK;
    boolean eraser = false;
    int strokeSize = 3;

    Stack<BufferedImage> undoStack = new Stack<>();
    Stack<BufferedImage> redoStack = new Stack<>();

    int lastX = -1, lastY = -1;

    public SketchPanel() {
        setBackground(Color.WHITE);
        setDoubleBuffered(true);

        addComponentListener(new java.awt.event.ComponentAdapter() {
            public void componentResized(java.awt.event.ComponentEvent e) {
                resizeCanvas();
                repaint();
            }
        });

        addMouseListener(new java.awt.event.MouseAdapter() {
            public void mousePressed(java.awt.event.MouseEvent e) {
                ensureCanvas();
                pushUndo();
                lastX = e.getX();
                lastY = e.getY();
            }

            public void mouseReleased(java.awt.event.MouseEvent e) {
                lastX = -1;
                lastY = -1;
            }
        });

        addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
            public void mouseDragged(java.awt.event.MouseEvent e) {
                ensureCanvas();

                int x = e.getX();
                int y = e.getY();

                g2.setColor(eraser ? Color.WHITE : drawColor);
                g2.setStroke(new BasicStroke(strokeSize, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawLine(lastX, lastY, x, y);
                repaint();

                if (networkOut != null && lastX >= 0 && lastY >= 0) {
                    int rgb = drawColor.getRGB();
                    int erflag = eraser ? 1 : 0;
                    networkOut.println("DRAW:" + networkUser + "|" +
                            lastX + "," + lastY + "," + x + "," + y + "," +
                            rgb + "," + erflag + "," + strokeSize);
                }

                lastX = x;
                lastY = y;
            }
        });
    }

    public void setNetworkSender(PrintWriter out, String username) {
        this.networkOut = out;
        this.networkUser = username == null ? "" : username;
    }

    private void ensureCanvas() {
        if (canvas == null) {
            canvas = new BufferedImage(Math.max(1,getWidth()), Math.max(1,getHeight()), BufferedImage.TYPE_INT_ARGB);
            g2 = canvas.createGraphics();
            g2.setColor(Color.WHITE);
            g2.fillRect(0,0,getWidth(),getHeight());
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setStroke(new BasicStroke(strokeSize, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.setColor(drawColor);
        }
    }

    private void resizeCanvas() {
        if (getWidth() <=0 || getHeight() <=0) return;
        BufferedImage newCanvas = new BufferedImage(getWidth(), getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = newCanvas.createGraphics();
        g.setColor(Color.WHITE); g.fillRect(0,0,getWidth(),getHeight());
        if (canvas != null) g.drawImage(canvas,0,0,null);
        g.dispose();
        canvas = newCanvas;
        g2 = canvas.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setStroke(new BasicStroke(strokeSize, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.setColor(drawColor);
    }

    public void setColor(Color c) {
        if (c==null) return;
        drawColor = c; eraser = false;
        if (g2 != null) g2.setColor(drawColor);
    }

    public void setEraserMode() { eraser = true; }

    public void setStrokeSize(int size) {
        strokeSize = Math.max(1,size);
        eraser = false;
        if (g2 != null) g2.setStroke(new BasicStroke(strokeSize, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    }

    void pushUndo() {
        if (canvas != null) { undoStack.push(copy(canvas)); redoStack.clear(); }
    }

    public void undo() {
        if (!undoStack.isEmpty()) {
            redoStack.push(copy(canvas));
            canvas = undoStack.pop();
            g2 = canvas.createGraphics();
            repaint();
        }
    }

    public void redo() {
        if (!redoStack.isEmpty()) {
            undoStack.push(copy(canvas));
            canvas = redoStack.pop();
            g2 = canvas.createGraphics();
            repaint();
        }
    }

    BufferedImage copy(BufferedImage img) {
        BufferedImage c = new BufferedImage(img.getWidth(), img.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics g = c.getGraphics(); g.drawImage(img,0,0,null); g.dispose(); return c;
    }

    public void processNetworkDraw(String cmd) {
        try {
            ensureCanvas();
            int pipe = cmd.indexOf("|");
            if (pipe < 0) return;
            String data = cmd.substring(pipe+1);
            String[] p = data.split(",");
            if (p.length < 7) return;
            int x1 = Integer.parseInt(p[0]); int y1 = Integer.parseInt(p[1]);
            int x2 = Integer.parseInt(p[2]); int y2 = Integer.parseInt(p[3]);
            int rgb = Integer.parseInt(p[4]); boolean er = "1".equals(p[5]); int stroke = Integer.parseInt(p[6]);

            g2.setColor(er ? Color.WHITE : new Color(rgb));
            g2.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawLine(x1,y1,x2,y2);
            repaint();
        } catch (Exception ignored) {}
    }

    @Override protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        ensureCanvas();
        g.drawImage(canvas,0,0,null);
        
        
    }
}
