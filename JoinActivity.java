package com.example.mafia;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import java.util.ArrayList;

public class JoinActivity extends AppCompatActivity {

    private EditText etHostIp;
    private Button btnJoinGame;
    private Button btnEnterGame;
    private String username;
    private String hostIp;
    private ArrayList<String> playerList = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_join);

        etHostIp = findViewById(R.id.et_host_ip);
        btnJoinGame = findViewById(R.id.btn_join_game);
        btnEnterGame = findViewById(R.id.btn_enter_game);

        username = getIntent().getStringExtra("username");

        btnEnterGame.setVisibility(Button.GONE);

        btnJoinGame.setOnClickListener(v -> {
            hostIp = etHostIp.getText().toString().trim();

            if (hostIp.isEmpty()) {
                Toast.makeText(this, "Enter the Host IP", Toast.LENGTH_SHORT).show();
                return;
            }

            Toast.makeText(this, "Connecting to host " + hostIp + ":8080...", Toast.LENGTH_SHORT).show();

            // Set listener BEFORE joining
            setupMessageListener();

            // Connect to the HOST IP
            NetworkManager.getInstance().joinGame(hostIp, username);

            btnEnterGame.setVisibility(Button.VISIBLE);
            btnEnterGame.setText("WAITING FOR GAME TO START...");
            btnEnterGame.setEnabled(false);
        });

        btnEnterGame.setOnClickListener(v -> {
            Intent intent = new Intent(JoinActivity.this, GameActivity.class);
            intent.putExtra("username", username);
            intent.putExtra("isHost", false);
            intent.putStringArrayListExtra("players", playerList);
            startActivity(intent);
            finish();
        });
    }

    private void setupMessageListener() {
        NetworkManager.getInstance().setMessageListener((type, data) -> {
            System.out.println("🎮 JoinActivity received: type=" + type + ", data=" + data);

            if (type.equals("START_GAME")) {
                runOnUiThread(() -> {
                    Toast.makeText(this, "Game starting!", Toast.LENGTH_SHORT).show();

                    // Parse player list from data
                    playerList.clear();
                    if (!data.isEmpty()) {
                        String[] playerArray = data.split(",");
                        for (String p : playerArray) {
                            playerList.add(p.trim());
                        }
                    }

                    // Add current player if not in list
                    if (!playerList.contains(username)) {
                        playerList.add(username);
                    }

                    System.out.println("📋 Players: " + playerList);

                    // Launch game activity
                    Intent intent = new Intent(JoinActivity.this, GameActivity.class);
                    intent.putExtra("username", username);
                    intent.putExtra("isHost", false);
                    intent.putStringArrayListExtra("players", playerList);
                    startActivity(intent);
                    finish();
                });
            }
        });
    }
}