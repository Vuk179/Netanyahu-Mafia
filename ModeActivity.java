package com.example.mafia;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class ModeActivity extends AppCompatActivity {

    private Button btnHost, btnJoin;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_mode);

        btnHost = findViewById(R.id.btn_host);
        btnJoin = findViewById(R.id.btn_join);

        String username = getIntent().getStringExtra("username");

        btnHost.setOnClickListener(v -> {
            Intent intent = new Intent(ModeActivity.this, HostLobbyActivity.class);  // ← CHANGE THIS
            intent.putExtra("username", username);
            intent.putExtra("isHost", true);
            startActivity(intent);
        });

        btnJoin.setOnClickListener(v -> {
            Intent intent = new Intent(ModeActivity.this, JoinActivity.class);
            intent.putExtra("username", username);
            startActivity(intent);
        });
    }
}