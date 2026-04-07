import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;

public class ChatServer {
    private static final int PORT = 5000;

    // A thread-safe list allows multiple client threads to add, remove, and iterate safely.
    private final List<ClientHandler> clients = new CopyOnWriteArrayList<>();

    private volatile boolean running;
    private ServerSocket serverSocket;
    private ServerDashboard dashboard;

    public static void main(String[] args) {
        ChatServer server = new ChatServer();

        if (args.length > 0 && args[0].equalsIgnoreCase("console")) {
            server.startServer();
        } else {
            SwingUtilities.invokeLater(() -> server.launchDashboard());
        }
    }

    private void launchDashboard() {
        dashboard = new ServerDashboard();
        dashboard.setVisible(true);
        startServerInBackground();
    }

    private synchronized void startServerInBackground() {
        if (running) {
            logMessage("Server is already running.");
            return;
        }

        Thread serverThread = new Thread(this::startServer, "ChatServer-Main");
        serverThread.start();
    }

    public void startServer() {
        synchronized (this) {
            if (running) {
                logMessage("Server is already running.");
                return;
            }
            running = true;
        }

        updateServerStatus(true);
        logMessage("Chat server is running on port " + PORT + "...");

        try (ServerSocket newServerSocket = new ServerSocket(PORT)) {
            serverSocket = newServerSocket;

            while (running) {
                try {
                    Socket clientSocket = newServerSocket.accept();

                    if (!running) {
                        clientSocket.close();
                        break;
                    }

                    ClientHandler clientHandler = new ClientHandler(clientSocket);
                    clients.add(clientHandler);
                    refreshClientList();

                    Thread clientThread = new Thread(
                        clientHandler,
                        "ClientHandler-" + clientSocket.getPort()
                    );
                    clientThread.start();
                } catch (SocketException e) {
                    if (running) {
                        logMessage("Server socket error: " + e.getMessage());
                    }
                }
            }
        } catch (IOException e) {
            logMessage("Server error: " + e.getMessage());
        } finally {
            shutdownServerResources();
        }
    }

    public synchronized void stopServer() {
        if (!running && serverSocket == null) {
            return;
        }

        running = false;

        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (IOException e) {
            logMessage("Error stopping server: " + e.getMessage());
        }

        for (ClientHandler client : clients) {
            client.disconnect();
        }
    }

    // Broadcasts a message to every connected client except the optional excluded sender.
    private void broadcast(String message, ClientHandler excludedClient) {
        for (ClientHandler client : clients) {
            if (client != excludedClient) {
                client.sendMessage(message);
            }
        }
    }

    private void shutdownServerResources() {
        running = false;
        serverSocket = null;

        for (ClientHandler client : clients) {
            client.disconnect();
        }

        updateServerStatus(false);
        refreshClientList();
        logMessage("Server stopped.");
    }

    private void logMessage(String message) {
        System.out.println(message);
        if (dashboard != null) {
            dashboard.appendLog(message);
        }
    }

    private void refreshClientList() {
        if (dashboard == null) {
            return;
        }

        List<String> usernames = new ArrayList<>();
        for (ClientHandler client : clients) {
            usernames.add(client.getDisplayName());
        }
        dashboard.updateClientList(usernames);
    }

    private void updateServerStatus(boolean isRunning) {
        if (dashboard != null) {
            dashboard.updateStatus(isRunning);
        }
    }

    private class ClientHandler implements Runnable {
        private final Socket socket;
        private BufferedReader reader;
        private PrintWriter writer;
        private String username;
        private boolean connected = true;

        ClientHandler(Socket socket) {
            this.socket = socket;
        }

        @Override
        public void run() {
            try {
                reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                writer = new PrintWriter(socket.getOutputStream(), true);

                // The first line received from a client is used as its display name.
                username = reader.readLine();
                if (username == null || username.trim().isEmpty()) {
                    username = "Guest-" + socket.getPort();
                } else {
                    username = username.trim();
                }

                refreshClientList();

                String joinMessage = "[Server] " + username + " joined the chat.";
                logMessage(joinMessage);
                broadcast(joinMessage, null);

                String clientMessage;
                while ((clientMessage = reader.readLine()) != null) {
                    String trimmedMessage = clientMessage.trim();
                    if (trimmedMessage.isEmpty()) {
                        continue;
                    }

                    String formattedMessage = username + ": " + trimmedMessage;
                    logMessage(formattedMessage);
                    broadcast(formattedMessage, this);
                }
            } catch (SocketException e) {
                logMessage("Connection lost with " + getDisplayName() + ".");
            } catch (IOException e) {
                logMessage("Error handling " + getDisplayName() + ": " + e.getMessage());
            } finally {
                disconnect();
            }
        }

        void sendMessage(String message) {
            if (writer != null) {
                writer.println(message);
            }
        }

        // Removes the client, closes resources, and sends one leave message.
        private synchronized void disconnect() {
            if (!connected) {
                return;
            }
            connected = false;

            clients.remove(this);

            try {
                if (!socket.isClosed()) {
                    socket.close();
                }
            } catch (IOException e) {
                logMessage("Error closing socket for " + getDisplayName() + ".");
            }

            if (writer != null) {
                writer.close();
            }

            try {
                if (reader != null) {
                    reader.close();
                }
            } catch (IOException e) {
                logMessage("Error closing reader for " + getDisplayName() + ".");
            }

            refreshClientList();

            if (username != null) {
                String leaveMessage = "[Server] " + username + " left the chat.";
                logMessage(leaveMessage);
                broadcast(leaveMessage, null);
            }
        }

        String getDisplayName() {
            return username == null ? "Connecting..." : username;
        }
    }

    private class ServerDashboard extends JFrame {
        private static final long serialVersionUID = 1L;

        private final JTextArea logArea = new JTextArea();
        private final DefaultListModel<String> connectedUsersModel = new DefaultListModel<>();
        private final JLabel statusLabel = new JLabel("Stopped", SwingConstants.CENTER);
        private final JLabel countLabel = new JLabel("Connected users: 0", SwingConstants.CENTER);
        private final JButton startButton = new JButton("Start Server");
        private final JButton stopButton = new JButton("Stop Server");

        ServerDashboard() {
            setTitle("Chat Server Dashboard");
            setSize(760, 480);
            setMinimumSize(new Dimension(680, 420));
            setLocationRelativeTo(null);
            setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);

            buildInterface();
            registerEvents();
        }

        private void buildInterface() {
            logArea.setEditable(false);

            JPanel topPanel = new JPanel(new GridLayout(1, 4, 10, 10));
            topPanel.add(new JLabel("Server Port: " + PORT, SwingConstants.CENTER));
            topPanel.add(statusLabel);
            topPanel.add(countLabel);
            topPanel.add(buildButtonPanel());

            JList<String> connectedUsersList = new JList<>(connectedUsersModel);
            JScrollPane userScrollPane = new JScrollPane(connectedUsersList);
            userScrollPane.setBorder(javax.swing.BorderFactory.createTitledBorder("Connected Users"));

            JScrollPane logScrollPane = new JScrollPane(logArea);
            logScrollPane.setBorder(javax.swing.BorderFactory.createTitledBorder("Server Log"));

            JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, userScrollPane, logScrollPane);
            splitPane.setDividerLocation(220);

            add(topPanel, BorderLayout.NORTH);
            add(splitPane, BorderLayout.CENTER);
        }

        private JPanel buildButtonPanel() {
            JPanel buttonPanel = new JPanel(new GridLayout(1, 2, 8, 0));
            buttonPanel.add(startButton);
            buttonPanel.add(stopButton);
            return buttonPanel;
        }

        private void registerEvents() {
            startButton.addActionListener(e -> startServerInBackground());
            stopButton.addActionListener(e -> stopServer());

            addWindowListener(new java.awt.event.WindowAdapter() {
                @Override
                public void windowClosing(java.awt.event.WindowEvent e) {
                    stopServer();
                }
            });
        }

        void appendLog(String message) {
            SwingUtilities.invokeLater(() -> {
                logArea.append(message + System.lineSeparator());
                logArea.setCaretPosition(logArea.getDocument().getLength());
            });
        }

        void updateClientList(List<String> usernames) {
            SwingUtilities.invokeLater(() -> {
                connectedUsersModel.clear();
                for (String username : usernames) {
                    connectedUsersModel.addElement(username);
                }
                countLabel.setText("Connected users: " + usernames.size());
            });
        }

        void updateStatus(boolean isRunning) {
            SwingUtilities.invokeLater(() -> {
                statusLabel.setText(isRunning ? "Running" : "Stopped");
                startButton.setEnabled(!isRunning);
                stopButton.setEnabled(isRunning);
            });
        }
    }
}
