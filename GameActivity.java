package com.example.mafia;

import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class GameActivity extends AppCompatActivity {

    private LinearLayout playersContainer;
    private TextView tvMyUsername;
    private TextView tvGamePhase;
    private TextView tvVoteCount;
    private Button btnVoteNight;
    private Button btnSkip;

    private int voteCount = 0;
    private int totalPlayers = 0;
    private boolean hasVoted = false;
    private String myUsername;
    private boolean isHost;
    private String gamePhase = "DAY"; // DAY or NIGHT

    private List<String> realPlayers = new ArrayList<>();
    private Map<String, Integer> eliminationVotes = new HashMap<>(); // Track votes during DAY
    private Map<String, String> playerVotedFor = new HashMap<>(); // Track who voted for whom

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_game);

        playersContainer = findViewById(R.id.players_container);
        tvMyUsername = findViewById(R.id.tv_my_username);
        tvGamePhase = findViewById(R.id.tv_game_phase);
        tvVoteCount = findViewById(R.id.tv_vote_count);
        btnVoteNight = findViewById(R.id.btn_vote_night);
        btnSkip = findViewById(R.id.btn_skip);

        myUsername = getIntent().getStringExtra("username");
        isHost = getIntent().getBooleanExtra("isHost", false);

        if (myUsername != null) {
            tvMyUsername.setText(myUsername + (isHost ? " (Host)" : " (You)"));
        }

        // Get the player list from intent
        ArrayList<String> intentPlayers = getIntent().getStringArrayListExtra("players");
        if (intentPlayers != null && !intentPlayers.isEmpty()) {
            realPlayers.addAll(intentPlayers);
        } else {
            // Fallback: just add current player
            if (myUsername != null) {
                realPlayers.add(myUsername);
            }
        }

        setupNetworkListener();

        refreshPlayerList();
        totalPlayers = realPlayers.size();
        updateVoteCount();
        updateGamePhaseDisplay();

        // Vote for Night Phase button (End Day)
        btnVoteNight.setOnClickListener(v -> {
            if (!gamePhase.equals("DAY")) {
                Toast.makeText(this, "Voting only during day phase!", Toast.LENGTH_SHORT).show();
                return;
            }
            if (hasVoted) {
                Toast.makeText(this, "You already voted to end day!", Toast.LENGTH_SHORT).show();
                return;
            }

            hasVoted = true;
            voteCount++;

            NetworkManager.getInstance().broadcast("VOTE_END_DAY", myUsername);

            updateVoteCount();
            Toast.makeText(this, "You voted to end the day!", Toast.LENGTH_SHORT).show();

            if (voteCount >= totalPlayers) {
                transitionToNight();
            }
        });

        // Skip button
        btnSkip.setOnClickListener(v -> {
            if (!gamePhase.equals("DAY")) {
                Toast.makeText(this, "Can only skip during day phase!", Toast.LENGTH_SHORT).show();
                return;
            }
            if (hasVoted) {
                Toast.makeText(this, "You already voted!", Toast.LENGTH_SHORT).show();
                return;
            }

            hasVoted = true;
            voteCount++;

            NetworkManager.getInstance().broadcast("VOTE_SKIP", myUsername);

            updateVoteCount();
            Toast.makeText(this, "You voted to skip!", Toast.LENGTH_SHORT).show();

            if (voteCount >= totalPlayers) {
                transitionToNight();
            }
        });
    }

    private void setupNetworkListener() {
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
                } else if (type.equals("VOTE_ELIMINATE")) {
                    String[] parts = data.split("\\|");
                    String voter = parts[0];
                    String target = parts.length > 1 ? parts[1] : "unknown";

                    // Remove old vote if player voted for someone else
                    if (playerVotedFor.containsKey(voter)) {
                        String oldTarget = playerVotedFor.get(voter);
                        eliminationVotes.put(oldTarget, eliminationVotes.getOrDefault(oldTarget, 1) - 1);
                    }

                    // Add new vote
                    playerVotedFor.put(voter, target);
                    eliminationVotes.put(target, eliminationVotes.getOrDefault(target, 0) + 1);

                    Toast.makeText(this, voter + " voted to eliminate " + target, Toast.LENGTH_SHORT).show();
                    refreshPlayerList();

                } else if (type.equals("VOTE_END_DAY")) {
                    if (!data.equals(myUsername)) {
                        voteCount++;
                        updateVoteCount();
                        Toast.makeText(this, data + " voted to end the day!", Toast.LENGTH_SHORT).show();

                        if (voteCount >= totalPlayers) {
                            transitionToNight();
                        }
                    }
                } else if (type.equals("VOTE_SKIP")) {
                    if (!data.equals(myUsername)) {
                        voteCount++;
                        updateVoteCount();
                        Toast.makeText(this, data + " voted to skip!", Toast.LENGTH_SHORT).show();

                        if (voteCount >= totalPlayers) {
                            transitionToNight();
                        }
                    }
                } else if (type.equals("TRANSITION_TO_NIGHT")) {
                    transitionToNight();
                }
            });
        });
    }

    private void transitionToNight() {
        gamePhase = "NIGHT";
        updateGamePhaseDisplay();
        hasVoted = false;
        voteCount = 0;
        btnVoteNight.setEnabled(false);
        btnSkip.setEnabled(false);

        // Eliminate player with most votes
        if (!eliminationVotes.isEmpty()) {
            String mostVotedPlayer = eliminationVotes.entrySet().stream()
                    .max(Map.Entry.comparingByValue())
                    .map(Map.Entry::getKey)
                    .orElse(null);

            if (mostVotedPlayer != null && realPlayers.contains(mostVotedPlayer)) {
                realPlayers.remove(mostVotedPlayer);
                totalPlayers = realPlayers.size();
                Toast.makeText(this, "💀 " + mostVotedPlayer + " has been eliminated!", Toast.LENGTH_LONG).show();
                NetworkManager.getInstance().broadcast("PLAYER_ELIMINATED", mostVotedPlayer);
            }
        }

        // Reset votes for next phase
        eliminationVotes.clear();
        playerVotedFor.clear();

        refreshPlayerList();
        Toast.makeText(this, "🌙 Day phase ended! Entering NIGHT PHASE 🌙", Toast.LENGTH_LONG).show();
    }

    private void refreshPlayerList() {
        playersContainer.removeAllViews();

        for (String player : realPlayers) {
            String displayName = player;
            boolean isMe = player.equals(myUsername);

            if (isMe) {
                displayName += isHost ? " (You - Host)" : " (You)";
            }

            // Show vote count during DAY phase
            int votes = eliminationVotes.getOrDefault(player, 0);
            if (gamePhase.equals("DAY") && votes > 0) {
                displayName += " [" + votes + " 🗳️]";
            }

            addPlayerWithEliminateButton(displayName, player, isMe);
        }
    }

    private void addPlayerWithEliminateButton(String displayName, String playerName, boolean isMe) {
        LinearLayout playerRow = new LinearLayout(this);
        playerRow.setOrientation(LinearLayout.HORIZONTAL);
        playerRow.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        playerRow.setBackgroundColor(0xFF333333);

        LinearLayout.LayoutParams rowParams = (LinearLayout.LayoutParams) playerRow.getLayoutParams();
        rowParams.setMargins(0, 0, 0, 8);

        // Player name button (takes 70% width)
        Button btnPlayer = new Button(this);
        btnPlayer.setText(displayName);
        btnPlayer.setTextSize(16);
        btnPlayer.setAllCaps(false);
        LinearLayout.LayoutParams playerParams = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 0.7f);
        playerParams.setMargins(0, 8, 4, 8);
        btnPlayer.setLayoutParams(playerParams);
        playerRow.addView(btnPlayer);

        // Action button - changes based on phase
        Button btnAction = new Button(this);
        btnAction.setTextSize(14);
        btnAction.setAllCaps(false);
        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 0.3f);
        actionParams.setMargins(4, 8, 0, 8);
        btnAction.setLayoutParams(actionParams);

        if (gamePhase.equals("DAY") && !isMe) {
            // DAY phase: Vote Out button
            btnAction.setText("Vote Out");
            btnAction.setBackgroundColor(0xFFFF9800);
            btnAction.setVisibility(LinearLayout.VISIBLE);

            btnAction.setOnClickListener(v -> {
                Toast.makeText(this, "You voted to eliminate " + playerName + "! 🗳️", Toast.LENGTH_SHORT).show();
                NetworkManager.getInstance().broadcast("VOTE_ELIMINATE", myUsername + "|" + playerName);
                btnAction.setEnabled(false);
                btnAction.setAlpha(0.5f);
            });
        } else if (gamePhase.equals("NIGHT") && !isMe) {
            // NIGHT phase: Eliminate button
            btnAction.setText("Eliminate");
            btnAction.setBackgroundColor(0xFFFF6B6B);
            btnAction.setVisibility(LinearLayout.VISIBLE);

            btnAction.setOnClickListener(v -> {
                Toast.makeText(this, "You voted to eliminate " + playerName + "! 🔫", Toast.LENGTH_SHORT).show();
                NetworkManager.getInstance().broadcast("VOTE_ELIMINATE", myUsername + "|" + playerName);
                btnAction.setEnabled(false);
                btnAction.setAlpha(0.5f);
            });
        } else {
            btnAction.setVisibility(LinearLayout.GONE);
        }

        playerRow.addView(btnAction);
        playersContainer.addView(playerRow);
    }

    private void updateVoteCount() {
        if (gamePhase.equals("DAY")) {
            tvVoteCount.setText("Votes to End Day: " + voteCount + " / " + totalPlayers);
        } else {
            tvVoteCount.setText("🌙 NIGHT PHASE - Mafia votes");
        }
    }

    private void updateGamePhaseDisplay() {
        tvGamePhase.setText("Phase: " + gamePhase);
        if (gamePhase.equals("DAY")) {
            tvGamePhase.setTextColor(0xFFFFD700); // Gold for day
            btnVoteNight.setText("☀️ END DAY");
            btnVoteNight.setEnabled(true);
            btnSkip.setEnabled(true);
        } else {
            tvGamePhase.setTextColor(0xFF4169E1); // Blue for night
            btnVoteNight.setText("🌙 END NIGHT");
        }
    }
}