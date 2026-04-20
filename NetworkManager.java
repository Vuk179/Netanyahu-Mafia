package com.example.mafia;

import android.content.Context;
import android.net.wifi.WifiManager;
import android.text.format.Formatter;
import java.io.*;
import java.net.*;
import java.util.*;

public class NetworkManager {

    private static NetworkManager instance;
    private ServerSocket serverSocket;
    private Socket socket;
    private PrintWriter out;
    private BufferedReader in;
    private boolean isHost = false;
    private final int port = 8080;

    private List<PrintWriter> clients = new ArrayList<>(); // All connected clients

    public interface MessageListener {
        void onMessageReceived(String type, String data);
    }

    private MessageListener listener;

    public static NetworkManager getInstance() {
        if (instance == null) instance = new NetworkManager();
        return instance;
    }

    public void setMessageListener(MessageListener listener) {
        this.listener = listener;
    }

    public String getLocalIpAddress(Context context) {
        try {
            WifiManager wifi = (WifiManager) context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            int ip = wifi.getConnectionInfo().getIpAddress();
            return Formatter.formatIpAddress(ip);
        } catch (Exception e) {
            return "192.168.1.???";
        }
    }

    // ==================== HOST ====================
    public void startServer(Context context, String username) {
        isHost = true;
        clients.clear();

        new Thread(() -> {
            try {
                serverSocket = new ServerSocket(port);
                System.out.println("✅ SERVER STARTED at " + getLocalIpAddress(context) + ":" + port);

                while (true) {
                    Socket clientSocket = serverSocket.accept();
                    PrintWriter clientOut = new PrintWriter(clientSocket.getOutputStream(), true);
                    clients.add(clientOut);
                    System.out.println("📱 New client connected. Total clients: " + clients.size());
                    new ClientHandler(clientSocket, clientOut).start();
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
        }).start();
    }

    // ==================== CLIENT ====================
    public void joinGame(String hostIp, String username) {
        new Thread(() -> {
            try {
                socket = new Socket(hostIp, port);
                out = new PrintWriter(socket.getOutputStream(), true);
                in = new BufferedReader(new InputStreamReader(socket.getInputStream()));

                sendMessage("JOIN", username);

                String line;
                while ((line = in.readLine()) != null) {
                    System.out.println("📨 Client received: " + line);
                    if (listener != null) {
                        String[] parts = line.split("\\|", 2);
                        listener.onMessageReceived(parts[0], parts.length > 1 ? parts[1] : "");
                    }
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
        }).start();
    }

    public void sendMessage(String type, String data) {
        if (out != null) {
            String message = type + "|" + data;
            System.out.println("📤 Client sending: " + message);
            out.println(message);
        }
    }
    public void sendPrivateMessage(String type, String data) {
        if (out != null && !isHost) {
            String message = type + "|" + data;
            System.out.println("📤 Client sending private: " + message);
            out.println(message);
        }
    }
    public void broadcast(String type, String data) {
        String message = type + "|" + data;
        System.out.println("📢 Host broadcasting: " + message + " to " + clients.size() + " clients");

        // Broadcast to all clients
        synchronized (clients) {
            for (PrintWriter clientOut : clients) {
                try {
                    clientOut.println(message);
                } catch (Exception e) {
                    System.err.println("❌ Error broadcasting to client: " + e.getMessage());
                }
            }
        }

        // Also notify host's own listener
        if (listener != null) {
            listener.onMessageReceived(type, data);
        }
    }

    // Client handler on host
    private class ClientHandler extends Thread {
        private final Socket clientSocket;
        private final PrintWriter clientOut;

        public ClientHandler(Socket socket, PrintWriter out) {
            this.clientSocket = socket;
            this.clientOut = out;
        }

        public void run() {
            try {
                BufferedReader reader = new BufferedReader(new InputStreamReader(clientSocket.getInputStream()));
                String line;
                while ((line = reader.readLine()) != null) {
                    System.out.println("📨 Host received from client: " + line);
                    String[] parts = line.split("\\|", 2);
                    String type = parts[0];
                    String data = parts.length > 1 ? parts[1] : "";

                    // Notify host's listener
                    if (listener != null) {
                        listener.onMessageReceived(type, data);
                    }

                    // IMPORTANT: Broadcast to ALL clients (this makes clients see each other's votes)
                    broadcast(type, data);
                }
            } catch (IOException e) {
                System.err.println("❌ Client disconnected or error: " + e.getMessage());
            }
        }
    }
}