# Java Socket Chat Application

A beginner-friendly Java chat application built with a client-server architecture using sockets, threads, and standard Java libraries only.

The project includes:

- `ChatServer.java`
- `ChatClient.java`

The application supports:

- multiple clients connected at the same time
- real-time message broadcasting
- join and leave notifications
- graceful handling of disconnections
- a Swing GUI for both the server and the client
- console fallback mode for terminal use

## Requirements

- Java JDK 8 or later
- VS Code 
- Java Extension Pack in VS Code is recommended

## Project Files

- `ChatServer.java`: starts the chat server and handles multiple clients
- `ChatClient.java`: starts the chat client in GUI mode by default, with an optional console mode

## How To Run In VS Code

1. Open the project folder in VS Code.
2. Open the built-in terminal in VS Code.
3. Compile the Java files:

```bash
javac ChatServer.java ChatClient.java
```

4. Start the server:

```bash
java ChatServer
```

5. Open one or more additional terminals in VS Code.
6. Start a client in each terminal:

```bash
java ChatClient
```

## Default GUI Mode

Both programs start in graphical mode by default.

### Server GUI

Run:

```bash
java ChatServer
```

The server window shows:

- current server status
- connected user count
- connected user list
- live server log
- start and stop buttons

### Client GUI

Run:

```bash
java ChatClient
```

The client window includes:

- server IP field
- username field
- connect button
- disconnect button
- chat messages area
- message input field
- send button

### Using The Client GUI

1. Enter the server IP address.
2. Enter a username.
3. Click `Connect`.
4. Type a message in the message box.
5. Click `Send` or press `Enter`.
6. To leave the chat, click `Disconnect` or type `exit`.

If the server is running on the same machine, use:

```text
127.0.0.1
```

## Console Mode

If you want to use the terminal version instead of the GUI:

### Start server in console mode

```bash
java ChatServer console
```

### Start client in console mode

```bash
java ChatClient console
```

### Using the console client

1. Enter the server IP address when prompted.
2. Enter your username.
3. Type messages and press `Enter`.
4. Type `exit` to disconnect cleanly.

## How The Application Works

### 1. Sockets

- The server creates a `ServerSocket` on port `5000`.
- Each client connects to the server using a `Socket`.
- The client sends its username first so the server can identify it.

### 2. Multithreading

- The server creates a separate thread for every connected client.
- This allows many users to chat at the same time.
- The client also uses separate threads:
  - one thread listens for incoming messages
  - one thread sends outgoing messages

### 3. Broadcasting

- When a client sends a message, the server receives it.
- The server loops through all active clients in a thread-safe list.
- The message is sent to every other connected client.

### 4. Join And Leave Notifications

- When a user connects, the server broadcasts a join message.
- When a user disconnects or loses connection, the server broadcasts a leave message.

### 5. Disconnection Handling

- Typing `exit` disconnects a client cleanly.
- If a client closes suddenly, the server catches the socket error and removes that client safely.
- The server updates the client list and continues running for everyone else.

## Testing With Multiple Clients

To test the app:

1. Start the server.
2. Open at least 3 client windows.
3. Connect each client with a different username.
4. Send messages from one client and confirm the others receive them in real time.
5. Disconnect one client and confirm the others see the leave notification.

## Common Commands

Compile:

```bash
javac ChatServer.java ChatClient.java
```

Run server GUI:

```bash
java ChatServer
```

Run client GUI:

```bash
java ChatClient
```

Run server console:

```bash
java ChatServer console
```

Run client console:

```bash
java ChatClient console
```

## Troubleshooting

### Port 5000 already in use

If you see an error that the port is unavailable, another program may already be using port `5000`. Close that program or change the port in both Java files.

### Client cannot connect

Check that:

- the server is running
- the IP address is correct
- port `5000` is allowed on your machine

### GUI does not open

Make sure:

- Java is installed correctly
- you are running the program in a desktop environment with Swing support
- you are not using a headless Java setup

## Notes

- Only standard Java libraries are used.
- The project is suitable for VS Code and Linux.
- Compiled `.class` files may appear after running `javac`.
