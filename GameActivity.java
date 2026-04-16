package com.example.mafia;

import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class GameActivity extends AppCompatActivity {

    private LinearLayout playersContainer;
    private TextView tvMyUsername;

    private List<String> playerNames = new ArrayList<>();
    private Role myRole;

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

        // For now we use fake players - later we'll receive real list from host
        playerNames.add("HostPlayer");
        playerNames.add(myUsername != null ? myUsername : "You");
        playerNames.add("Player2");
        playerNames.add("Player3");

        // Assign roles only when game starts (balanced)
        assignRoles();

        refreshPlayerList();
    }

    private void assignRoles() {
        Collections.shuffle(playerNames);

        // Simple random roles (1 Mafia, rest Citizens for now)
        if (!playerNames.isEmpty()) {
            myRole = new Role("Citizen"); // default
            // Host gets to know his role
            if (getIntent().getBooleanExtra("isHost", false)) {
                Toast.makeText(this, "Roles assigned! You are " + myRole.getName(), Toast.LENGTH_LONG).show();
            }
        }
    }

    private void refreshPlayerList() {
        playersContainer.removeAllViews();

        for (String name : playerNames) {
            TextView tv = new TextView(this);
            tv.setText(name);
            tv.setTextSize(19);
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
}