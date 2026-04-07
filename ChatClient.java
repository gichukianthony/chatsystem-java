import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.Scanner;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;

public class ChatClient {
    private static final int PORT = 5000;

    private Socket socket;
    private BufferedReader reader;
    private PrintWriter writer;
    private volatile boolean running;

    public static void main(String[] args) {
        if (args.length > 0 && args[0].equalsIgnoreCase("console")) {
            new ChatClient().startConsoleClient();
        } else {
            SwingUtilities.invokeLater(() -> {
                ChatClientUI guiClient = new ChatClientUI();
                guiClient.setVisible(true);
            });
        }
    }

    public void startConsoleClient() {
        Scanner scanner = new Scanner(System.in);

        String serverIp = promptForServerIp(scanner);
        String username = promptForUsername(scanner);

        try {
            connect(serverIp, username);
            System.out.println("Connected to the chat server.");
            System.out.println("Type your messages below. Enter 'exit' to disconnect.");

            // One thread keeps listening for incoming messages from the server.
            Thread listenerThread = new Thread(new ServerListener(), "ConsoleServerListener");

            // Another thread reads the user's keyboard input and sends it.
            Thread senderThread = new Thread(() -> sendConsoleMessages(scanner), "ConsoleMessageSender");
            senderThread.setDaemon(true);

            listenerThread.start();
            senderThread.start();

            listenerThread.join();
        } catch (IOException e) {
            System.out.println("Could not connect to the server: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.out.println("Client interrupted.");
        } finally {
            closeConnection();
        }
    }

    private String promptForServerIp(Scanner scanner) {
        System.out.print("Enter server IP address (press Enter for 127.0.0.1): ");
        String serverIp = scanner.nextLine().trim();
        return serverIp.isEmpty() ? "127.0.0.1" : serverIp;
    }

    private String promptForUsername(Scanner scanner) {
        while (true) {
            System.out.print("Enter your username: ");
            String username = scanner.nextLine().trim();
            if (!username.isEmpty()) {
                return username;
            }
            System.out.println("Username cannot be empty.");
        }
    }

    private void connect(String serverIp, String username) throws IOException {
        socket = new Socket(serverIp, PORT);
        reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
        writer = new PrintWriter(socket.getOutputStream(), true);
        running = true;

        // The username is sent first so the server can identify this client.
        writer.println(username);
    }

    private void sendConsoleMessages(Scanner scanner) {
        try {
            while (running && scanner.hasNextLine()) {
                String message = scanner.nextLine().trim();

                if (message.equalsIgnoreCase("exit")) {
                    closeConnection();
                    break;
                }

                if (!message.isEmpty() && writer != null) {
                    writer.println(message);
                }
            }
        } catch (Exception e) {
            if (running) {
                System.out.println("Error sending message: " + e.getMessage());
            }
        }
    }

    private synchronized void closeConnection() {
        running = false;

        try {
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        } catch (IOException e) {
            System.out.println("Error closing socket: " + e.getMessage());
        } finally {
            socket = null;
        }

        if (writer != null) {
            writer.close();
            writer = null;
        }

        try {
            if (reader != null) {
                reader.close();
            }
        } catch (IOException e) {
            System.out.println("Error closing reader: " + e.getMessage());
        } finally {
            reader = null;
        }
    }

    private class ServerListener implements Runnable {
        @Override
        public void run() {
            try {
                String serverMessage;
                while (running && (serverMessage = reader.readLine()) != null) {
                    System.out.println(serverMessage);
                }

                if (running) {
                    System.out.println("Disconnected from server.");
                }
            } catch (IOException e) {
                if (running) {
                    System.out.println("Connection error: " + e.getMessage());
                }
            } finally {
                closeConnection();
            }
        }
    }

    // Swing-based interface that gives the chat app a full graphical client view.
    private static class ChatClientUI extends JFrame {
        private static final long serialVersionUID = 1L;
        private static final String DISCONNECT_SIGNAL = "__DISCONNECT__";

        private Socket socket;
        private BufferedReader reader;
        private PrintWriter writer;
        private volatile boolean running;

        private final BlockingQueue<String> outgoingMessages = new LinkedBlockingQueue<>();

        private final JTextField serverIpField = new JTextField("127.0.0.1");
        private final JTextField usernameField = new JTextField();
        private final JTextArea chatArea = new JTextArea();
        private final JTextField messageField = new JTextField();
        private final JButton connectButton = new JButton("Connect");
        private final JButton disconnectButton = new JButton("Disconnect");
        private final JButton sendButton = new JButton("Send");
        private final JLabel statusLabel = new JLabel("Disconnected", SwingConstants.CENTER);

        ChatClientUI() {
            setTitle("Java Socket Chat");
            setSize(760, 500);
            setMinimumSize(new Dimension(680, 420));
            setLocationRelativeTo(null);
            setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);

            buildInterface();
            registerEvents();
            updateConnectedState(false);
        }

        private void buildInterface() {
            chatArea.setEditable(false);
            chatArea.setLineWrap(true);
            chatArea.setWrapStyleWord(true);

            JPanel connectionPanel = new JPanel(new GridLayout(2, 4, 8, 8));
            connectionPanel.setBorder(BorderFactory.createTitledBorder("Connection"));
            connectionPanel.add(new JLabel("Server IP:"));
            connectionPanel.add(serverIpField);
            connectionPanel.add(new JLabel("Username:"));
            connectionPanel.add(usernameField);
            connectionPanel.add(connectButton);
            connectionPanel.add(disconnectButton);
            connectionPanel.add(new JLabel("Status:"));
            connectionPanel.add(statusLabel);

            JPanel sendPanel = new JPanel(new BorderLayout(8, 0));
            sendPanel.setBorder(BorderFactory.createTitledBorder("Send Message"));
            sendPanel.add(messageField, BorderLayout.CENTER);
            sendPanel.add(sendButton, BorderLayout.EAST);

            JScrollPane chatScrollPane = new JScrollPane(chatArea);
            chatScrollPane.setBorder(BorderFactory.createTitledBorder("Chat Messages"));

            add(connectionPanel, BorderLayout.NORTH);
            add(chatScrollPane, BorderLayout.CENTER);
            add(sendPanel, BorderLayout.SOUTH);
        }

        private void registerEvents() {
            connectButton.addActionListener(e -> connectToServer());
            disconnectButton.addActionListener(e -> disconnectFromServer(true));
            sendButton.addActionListener(e -> queueMessageFromInput());
            messageField.addActionListener(e -> queueMessageFromInput());

            addWindowListener(new java.awt.event.WindowAdapter() {
                @Override
                public void windowClosing(java.awt.event.WindowEvent e) {
                    disconnectFromServer(false);
                }
            });
        }

        private void connectToServer() {
            String serverIp = serverIpField.getText().trim();
            String username = usernameField.getText().trim();

            if (serverIp.isEmpty()) {
                serverIp = "127.0.0.1";
                serverIpField.setText(serverIp);
            }

            if (username.isEmpty()) {
                JOptionPane.showMessageDialog(
                    this,
                    "Please enter a username before connecting.",
                    "Missing Username",
                    JOptionPane.WARNING_MESSAGE
                );
                return;
            }

            try {
                socket = new Socket(serverIp, PORT);
                reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                writer = new PrintWriter(socket.getOutputStream(), true);
                running = true;

                writer.println(username);
                appendMessage("[Client] Connected to the chat server.");
                updateConnectedState(true);

                startServerListener();
                startSenderThread();
            } catch (IOException e) {
                appendMessage("[Client] Could not connect: " + e.getMessage());
                disconnectFromServer(false);
            }
        }

        private void startServerListener() {
            Thread listenerThread = new Thread(() -> {
                try {
                    String serverMessage;
                    while (running && (serverMessage = reader.readLine()) != null) {
                        appendMessage(serverMessage);
                    }

                    if (running) {
                        appendMessage("[Client] Server disconnected.");
                    }
                } catch (IOException e) {
                    if (running) {
                        appendMessage("[Client] Connection error: " + e.getMessage());
                    }
                } finally {
                    disconnectFromServer(false);
                }
            }, "GuiServerListener");

            listenerThread.setDaemon(true);
            listenerThread.start();
        }

        private void startSenderThread() {
            Thread senderThread = new Thread(() -> {
                try {
                    while (running) {
                        String message = outgoingMessages.take();

                        if (DISCONNECT_SIGNAL.equals(message)) {
                            break;
                        }

                        if (writer != null) {
                            writer.println(message);
                        }
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }, "GuiMessageSender");

            senderThread.setDaemon(true);
            senderThread.start();
        }

        private void queueMessageFromInput() {
            if (!running) {
                appendMessage("[Client] Connect to the server first.");
                return;
            }

            String message = messageField.getText().trim();
            if (message.isEmpty()) {
                return;
            }

            messageField.setText("");

            if (message.equalsIgnoreCase("exit")) {
                disconnectFromServer(true);
                return;
            }

            outgoingMessages.offer(message);
        }

        private synchronized void disconnectFromServer(boolean showMessage) {
            if (!running && socket == null && reader == null && writer == null) {
                updateConnectedState(false);
                return;
            }

            boolean wasRunning = running;
            running = false;
            outgoingMessages.offer(DISCONNECT_SIGNAL);

            try {
                if (socket != null && !socket.isClosed()) {
                    socket.close();
                }
            } catch (IOException ignored) {
                // Closing during shutdown is safe to ignore in the GUI.
            } finally {
                socket = null;
            }

            if (writer != null) {
                writer.close();
                writer = null;
            }

            try {
                if (reader != null) {
                    reader.close();
                }
            } catch (IOException ignored) {
                // Closing during shutdown is safe to ignore in the GUI.
            } finally {
                reader = null;
            }

            updateConnectedState(false);

            if (showMessage && wasRunning) {
                appendMessage("[Client] Disconnected from the chat server.");
            }
        }

        private void updateConnectedState(boolean connected) {
            SwingUtilities.invokeLater(() -> {
                connectButton.setEnabled(!connected);
                disconnectButton.setEnabled(connected);
                sendButton.setEnabled(connected);
                messageField.setEnabled(connected);
                serverIpField.setEnabled(!connected);
                usernameField.setEnabled(!connected);
                statusLabel.setText(connected ? "Connected" : "Disconnected");
            });
        }

        private void appendMessage(String message) {
            SwingUtilities.invokeLater(() -> {
                chatArea.append(message + System.lineSeparator());
                chatArea.setCaretPosition(chatArea.getDocument().getLength());
            });
        }
    }
}
