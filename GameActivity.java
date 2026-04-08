package com.example.mafia;   // ← Change to your actual package name

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;

public class GameActivity extends AppCompatActivity {

    private LinearLayout playersContainer;
    private TextView tvMyUsername;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_game);

        playersContainer = findViewById(R.id.players_container);
        tvMyUsername = findViewById(R.id.tv_my_username);

        String myUsername = getIntent().getStringExtra("username");
        boolean isHost = getIntent().getBooleanExtra("isHost", false);

        if (myUsername != null) {
            tvMyUsername.setText(myUsername);
        }

        // For now, add fake players (we will replace with real list later)
        addPlayerToList("Player2895 (Host)");
        addPlayerToList("CoolGuy123");
        addPlayerToList("NightKiller");
        addPlayerToList("DoctorWho");

        // If this player is NOT the host, hide host-only buttons later
        if (!isHost) {
            // We can hide buttons here in future
        }
    }

    private void addPlayerToList(String playerName) {
        TextView tv = new TextView(this);
        tv.setText(playerName);
        tv.setTextSize(18);
        tv.setTextColor(0xFFFFFFFF);
        tv.setBackgroundColor(0xFF333333);
        tv.setPadding(40, 40, 40, 40);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 0, 0, 12);
        tv.setLayoutParams(params);

        playersContainer.addView(tv);
    }
}