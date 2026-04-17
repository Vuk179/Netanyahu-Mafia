package com.example.mafia;

import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import java.util.ArrayList;
import java.util.List;

public class GameActivity extends AppCompatActivity {

    private LinearLayout playersContainer;
    private TextView tvMyUsername;
    private TextView tvVoteCount;
    private Button btnVoteNight;

    private int voteCount = 0;
    private int totalPlayers = 0;
    private boolean hasVoted = false;
    private String myUsername;
    private boolean isHost;

    private List<String> realPlayers = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_game);

        playersContainer = findViewById(R.id.players_container);
        tvMyUsername = findViewById(R.id.tv_my_username);
        tvVoteCount = findViewById(R.id.tv_vote_count);
        btnVoteNight = findViewById(R.id.btn_vote_night);

        myUsername = getIntent().getStringExtra("username");
        isHost = getIntent().getBooleanExtra("isHost", false);

        if (myUsername != null) {
            tvMyUsername.setText(myUsername + (isHost ? " (Host)" : " (You)"));
        }

        playersContainer.removeAllViews();

        // Initialize real players
        realPlayers.clear();
        realPlayers.add("HostPlayer");   // Host is always there
        if (myUsername != null) {
            realPlayers.add(myUsername);
        }

        refreshPlayerList();

        totalPlayers = realPlayers.size();
        updateVoteCount();   // Now safe to call

        // Vote button
        btnVoteNight.setOnClickListener(v -> {
            if (hasVoted) {
                Toast.makeText(this, "You already voted!", Toast.LENGTH_SHORT).show();
                return;
            }

            hasVoted = true;
            voteCount++;

            NetworkManager.getInstance().sendMessage("VOTE_NIGHT", myUsername);

            updateVoteCount();
            Toast.makeText(this, "You voted for Night!", Toast.LENGTH_SHORT).show();

            if (voteCount >= totalPlayers) {
                Toast.makeText(this, "All players voted! Moving to Night phase...", Toast.LENGTH_LONG).show();
            }
        });

        // Network listener for real-time updates
        NetworkManager.getInstance().setMessageListener((type, data) -> {
            runOnUiThread(() -> {
                if (type.equals("JOIN")) {
                    if (!realPlayers.contains(data)) {
                        realPlayers.add(data);
                        refreshPlayerList();
                        totalPlayers = realPlayers.size();
                        updateVoteCount();
                        Toast.makeText(this, data + " joined the game!", Toast.LENGTH_SHORT).show();
                    }
                } else if (type.equals("VOTE_NIGHT")) {
                    voteCount++;
                    updateVoteCount();
                    Toast.makeText(this, data + " voted for Night!", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private void refreshPlayerList() {
        playersContainer.removeAllViews();

        for (String player : realPlayers) {
            String displayName = player;
            if (player.equals(myUsername)) {
                displayName += isHost ? " (You - Host)" : " (You)";
            }
            addPlayer(displayName);
        }
    }

    private void addPlayer(String name) {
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

    private void updateVoteCount() {
        tvVoteCount.setText("Votes for Night: " + voteCount + " / " + totalPlayers);
    }
}