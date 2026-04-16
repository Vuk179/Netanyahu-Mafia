package com.example.mafia;   // ← Make sure this matches your actual package name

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
    private int port = 8080;
    private List<Player> players = new ArrayList<>();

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
        players.add(new Player(username, true));

        new Thread(() -> {
            try {
                serverSocket = new ServerSocket(port);
                String ip = getLocalIpAddress(context);
                System.out.println("✅ SERVER STARTED at " + ip + ":" + port);

                while (true) {
                    Socket clientSocket = serverSocket.accept();
                    new ClientHandler(clientSocket).start();
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
        }).start();
    }

    // ==================== CLIENT ====================
    public void joinGame(String hostIp, int port, String username) {
        new Thread(() -> {
            try {
                socket = new Socket(hostIp, port);
                out = new PrintWriter(socket.getOutputStream(), true);
                in = new BufferedReader(new InputStreamReader(socket.getInputStream()));

                sendMessage("JOIN", username);

                String line;
                while ((line = in.readLine()) != null) {
                    if (listener != null) {
                        String[] parts = line.split("\\|", 2);
                        String type = parts[0];
                        String data = parts.length > 1 ? parts[1] : "";
                        listener.onMessageReceived(type, data);
                    }
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
        }).start();
    }

    public void sendMessage(String type, String data) {
        if (out != null) {
            out.println(type + "|" + data);
        }
    }

    // Inner class for handling clients
    // Inner class for handling clients on host
    private class ClientHandler extends Thread {
        private final Socket clientSocket;

        public ClientHandler(Socket socket) {
            this.clientSocket = socket;
        }

        public void run() {
            try {
                BufferedReader reader = new BufferedReader(new InputStreamReader(clientSocket.getInputStream()));
                String line;
                while ((line = reader.readLine()) != null) {
                    System.out.println("Received from client: " + line);

                    if (line.startsWith("JOIN|")) {
                        String username = line.substring(5);
                        // Notify Host Lobby
                        if (listener != null) {
                            listener.onMessageReceived("JOIN", username);
                        }
                    }
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }
}