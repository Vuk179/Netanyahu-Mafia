package com.example.mafia;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import java.util.Random;

public class LobbyActivity extends AppCompatActivity {

    private TextView tvRoomCode;
    private TextView tvPlayers;
    private TextView tvWaiting;
    private Button btnGameSettings;
    private Button btnStartGame;
    private Button btnGoToGame;

    private String myUsername;
    private boolean isHost = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_lobby);

        tvRoomCode = findViewById(R.id.tv_room_code);
        tvPlayers = findViewById(R.id.tv_players);
        tvWaiting = findViewById(R.id.tv_waiting);
        btnGameSettings = findViewById(R.id.btn_game_settings);
        btnStartGame = findViewById(R.id.btn_start_game);
        btnGoToGame = findViewById(R.id.btn_go_to_game);

        myUsername = getIntent().getStringExtra("username");
        isHost = getIntent().getBooleanExtra("isHost", false);

        String ip = NetworkManager.getInstance().getLocalIpAddress(this);

        tvRoomCode.setText("Room Code: " + generateRoomCode() + "\nIP: " + ip + ":8080\nHost: " + myUsername);

        tvPlayers.setText("Connected Players:\n• " + myUsername + (isHost ? " (Host)" : " (You)"));

        if (isHost) {
            btnGameSettings.setVisibility(View.VISIBLE);
            btnStartGame.setVisibility(View.VISIBLE);
            tvWaiting.setVisibility(View.GONE);

            NetworkManager.getInstance().startServer(this, myUsername);
        } else {
            btnGameSettings.setVisibility(View.GONE);
            btnStartGame.setVisibility(View.GONE);
            tvWaiting.setVisibility(View.VISIBLE);
            btnGoToGame.setVisibility(View.VISIBLE);
        }

        // Listener
        NetworkManager.getInstance().setMessageListener((type, data) -> {
            runOnUiThread(() -> {
                if (type.equals("JOIN")) {
                    if (!data.equals(myUsername) && !tvPlayers.getText().toString().contains(data)) {
                        tvPlayers.append("\n• " + data);
                        Toast.makeText(this, data + " has joined!", Toast.LENGTH_SHORT).show();
                    }
                } else if (type.equals("START_GAME")) {
                    moveToGame();
                }
            });
        });

        // Host start
        btnStartGame.setOnClickListener(v -> {
            NetworkManager.getInstance().sendMessage("START_GAME", myUsername);
            moveToGame();
        });

        // Joined player manual button
        btnGoToGame.setOnClickListener(v -> moveToGame());
    }

    private void moveToGame() {
        Intent intent = new Intent(LobbyActivity.this, GameActivity.class);
        intent.putExtra("username", myUsername);
        intent.putExtra("isHost", isHost);
        startActivity(intent);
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