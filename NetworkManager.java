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
    private int port = 8080;

    public interface MessageListener {
        void onMessageReceived(String message);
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

    // HOST: Start server
    public void startServer(Context context, String username) {
        isHost = true;
        new Thread(() -> {
            try {
                serverSocket = new ServerSocket(port);
                String ip = getLocalIpAddress(context);
                System.out.println("Server started at " + ip + ":" + port);

                while (true) {
                    Socket client = serverSocket.accept();
                    System.out.println("Player joined from " + client.getInetAddress());
                    // For now just print
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
        }).start();
    }

    // CLIENT: Join server
    public void joinGame(String hostIp, int port, String username) {
        new Thread(() -> {
            try {
                socket = new Socket(hostIp, port);
                out = new PrintWriter(socket.getOutputStream(), true);
                in = new BufferedReader(new InputStreamReader(socket.getInputStream()));

                out.println("JOIN|" + username);

                String line;
                while ((line = in.readLine()) != null) {
                    if (listener != null) {
                        listener.onMessageReceived(line);
                    }
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
        }).start();
    }

    public void sendMessage(String message) {
        if (out != null) {
            out.println(message);
        }
    }
}