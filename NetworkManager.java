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

    private List<PrintWriter> clients = new ArrayList<>(); // For broadcasting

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

        new Thread(() -> {
            try {
                serverSocket = new ServerSocket(port);
                System.out.println("✅ SERVER STARTED at " + getLocalIpAddress(context) + ":" + port);

                while (true) {
                    Socket clientSocket = serverSocket.accept();
                    PrintWriter clientOut = new PrintWriter(clientSocket.getOutputStream(), true);
                    clients.add(clientOut);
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
            out.println(type + "|" + data);
        }
    }

    // Broadcast from host to all clients
    private void broadcast(String type, String data) {
        String message = type + "|" + data;
        for (PrintWriter clientOut : clients) {
            clientOut.println(message);
        }
        // Also notify local listener (host)
        if (listener != null) listener.onMessageReceived(type, data);
    }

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
                    if (line.startsWith("JOIN|")) {
                        String username = line.substring(5);
                        broadcast("JOIN", username);
                    } else if (line.startsWith("START_GAME")) {
                        broadcast("START_GAME", "");
                    }
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }
}