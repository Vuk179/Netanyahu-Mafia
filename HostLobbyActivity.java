package com.example.mafia;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import android.content.ClipData;
import android.content.ClipboardManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class HostLobbyActivity extends AppCompatActivity {

    private TextView tvRoomCode;
    private TextView tvPlayers;
    private Button btnCopyCode;
    private Button btnGameSettings;
    private Button btnStartGame;
    private String username;
    private List<String> playerList = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_host_lobby);

        tvRoomCode = findViewById(R.id.tv_room_code);
        tvPlayers = findViewById(R.id.tv_players);
        btnCopyCode = findViewById(R.id.btn_copy_code);
        btnGameSettings = findViewById(R.id.btn_game_settings);
        Button btnSimulateJoin = findViewById(R.id.btn_simulate_join);
        btnStartGame = findViewById(R.id.btn_start_game);

        username = getIntent().getStringExtra("username");

        NetworkManager nm = NetworkManager.getInstance();
        String ip = nm.getLocalIpAddress(this);
        String roomCode = generateRoomCode();

        tvRoomCode.setText("Room Code:\n" + roomCode + "\n\nIP: " + ip + ":8080\nHost: " + username);

        // Add host to player list
        playerList.add(username);

        // Start the server
        nm.startServer(this, username);

        tvPlayers.setText("Connected Players:\n• " + username + " (Host)");

        btnCopyCode.setOnClickListener(v -> {
            ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            ClipData clip = ClipData.newPlainText("Room Code", roomCode);
            clipboard.setPrimaryClip(clip);
            Toast.makeText(this, "Copied: " + roomCode, Toast.LENGTH_SHORT).show();
        });

        btnSimulateJoin.setOnClickListener(v -> {
            Toast.makeText(this, "Simulated player joined!", Toast.LENGTH_SHORT).show();
            tvPlayers.append("\n• Player" + (tvPlayers.getText().toString().split("\n").length) + " (Joined)");
        });

        btnGameSettings.setOnClickListener(v -> {
            Intent intent = new Intent(this, GameSettingsActivity.class);
            startActivity(intent);
        });

        btnStartGame.setOnClickListener(v -> {
            // Move broadcast to background thread
            new Thread(() -> {
                String playerListStr = String.join(",", playerList);
                NetworkManager.getInstance().broadcast("START_GAME", playerListStr);
            }).start();

            // Host goes to game screen (on main thread)
            runOnUiThread(() -> {
                Intent intent = new Intent(HostLobbyActivity.this, GameActivity.class);
                intent.putExtra("username", username);
                intent.putExtra("isHost", true);
                intent.putStringArrayListExtra("players", new ArrayList<>(playerList));
                startActivity(intent);
                finish();
            });
        });

        // Listen for players joining
        NetworkManager.getInstance().setMessageListener((type, data) -> {
            runOnUiThread(() -> {
                if (type.equals("JOIN")) {
                    if (!playerList.contains(data)) {
                        playerList.add(data);
                        tvPlayers.append("\n• " + data + " (Joined)");
                        Toast.makeText(this, data + " has joined the game!", Toast.LENGTH_SHORT).show();
                    }
                }
            });
        });
    }

    private String generateRoomCode() {
        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
        StringBuilder sb = new StringBuilder();
        Random random = new Random();
        for (int i = 0; i < 6; i++) {
            sb.append(chars.charAt(random.nextInt(chars.length())));
        }
        return sb.toString();
    }
}