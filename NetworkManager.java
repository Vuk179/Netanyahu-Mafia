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

    private List<PrintWriter> clients = new ArrayList<>();
    private String hostIp;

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

    public boolean isConnectedToHost() {
        return socket != null && socket.isConnected();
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
        this.hostIp = hostIp;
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
                System.err.println("Failed to connect to host: " + e.getMessage());
                e.printStackTrace();
            }
        }).start();
    }

    public void sendMessage(String type, String data) {
        if (out != null) {
            out.println(type + "|" + data);
        }
    }

    // Broadcast - works differently for HOST vs CLIENT
    public void broadcast(String type, String data) {
        String message = type + "|" + data;

        new Thread(() -> {
            if (isHost) {
                // HOST: Send to all connected clients
                for (PrintWriter clientOut : clients) {
                    clientOut.println(message);
                }
                // Also notify local listener
                if (listener != null) listener.onMessageReceived(type, data);
            } else {
                // CLIENT: Send to host (which will relay to all other clients)
                sendMessage(type, data);
            }
        }).start();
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
                        broadcastToAllClients("JOIN", username);
                    } else if (line.startsWith("VOTE_END_DAY|")) {
                        String voter = line.substring(13);
                        broadcastToAllClients("VOTE_END_DAY", voter);
                    } else if (line.startsWith("VOTE_SKIP|")) {
                        String voter = line.substring(10);
                        broadcastToAllClients("VOTE_SKIP", voter);
                    } else if (line.startsWith("VOTE_ELIMINATE|")) {
                        String voteData = line.substring(15);
                        broadcastToAllClients("VOTE_ELIMINATE", voteData);
                    } else if (line.startsWith("START_GAME")) {
                        String playerList = line.substring(10).isEmpty() ? "" : line.substring(11);
                        broadcastToAllClients("START_GAME", playerList);
                    } else if (line.startsWith("PLAYER_ELIMINATED|")) {
                        String eliminated = line.substring(18);
                        broadcastToAllClients("PLAYER_ELIMINATED", eliminated);
                    }
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    // Helper method for host to broadcast to all clients
    private void broadcastToAllClients(String type, String data) {
        String message = type + "|" + data;
        for (PrintWriter clientOut : clients) {
            clientOut.println(message);
        }
        // Also notify host's local listener
        if (listener != null && isHost) {
            listener.onMessageReceived(type, data);
        }
    }
}