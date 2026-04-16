package com.example.mafia;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class JoinActivity extends AppCompatActivity {

    private EditText etHostIp;
    private Button btnJoinGame;
    private Button btnEnterGame;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_join);

        etHostIp = findViewById(R.id.et_host_ip);
        btnJoinGame = findViewById(R.id.btn_join_game);
        btnEnterGame = findViewById(R.id.btn_enter_game);

        String username = getIntent().getStringExtra("username");

        btnEnterGame.setVisibility(Button.GONE);

        btnJoinGame.setOnClickListener(v -> {
            String hostIp = etHostIp.getText().toString().trim();

            if (hostIp.isEmpty()) {
                Toast.makeText(this, "Enter the Host IP", Toast.LENGTH_SHORT).show();
                return;
            }

            Toast.makeText(this, "Connecting to " + hostIp + ":8080...", Toast.LENGTH_SHORT).show();

            NetworkManager.getInstance().joinGame(hostIp, 8080, username);

            btnEnterGame.setVisibility(Button.VISIBLE);
            Toast.makeText(this, "Connected! Tap ENTER GAME when host starts", Toast.LENGTH_LONG).show();
        });

        btnEnterGame.setOnClickListener(v -> {
            Intent intent = new Intent(JoinActivity.this, GameActivity.class);
            intent.putExtra("username", username);
            intent.putExtra("isHost", false);
            startActivity(intent);
        });
        // Listen for host starting the game
        NetworkManager.getInstance().setMessageListener((type, data) -> {
            if (type.equals("START_GAME")) {
                runOnUiThread(() -> {
                    Toast.makeText(this, "Host started the game!", Toast.LENGTH_SHORT).show();
                    Intent intent = new Intent(JoinActivity.this, GameActivity.class);
                    intent.putExtra("username", username);
                    intent.putExtra("isHost", false);
                    startActivity(intent);
                });
            }
        });
    }
}