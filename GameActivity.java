package com.example.mafia;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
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
    private String gamePhase = "DAY";

    private List<String> realPlayers = new ArrayList<>();
    private List<String> playersWhoVoted = new ArrayList<>();
    private Map<String, Integer> eliminationVotes = new HashMap<>();
    private Map<String, String> playerVotedFor = new HashMap<>();

    private Handler mainHandler;
    private NetworkManager.MessageListener gameListener;
    private boolean isActivityActive = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_game);

        try {
            playersContainer = findViewById(R.id.players_container);
            tvMyUsername = findViewById(R.id.tv_my_username);
            tvGamePhase = findViewById(R.id.tv_game_phase);
            tvVoteCount = findViewById(R.id.tv_vote_count);
            btnVoteNight = findViewById(R.id.btn_vote_night);
            btnSkip = findViewById(R.id.btn_skip);

            mainHandler = new Handler(Looper.getMainLooper());

            myUsername = getIntent().getStringExtra("username");
            isHost = getIntent().getBooleanExtra("isHost", false);

            if (myUsername != null) {
                tvMyUsername.setText(myUsername + (isHost ? " (Host)" : " (You)"));
            }

            ArrayList<String> intentPlayers = getIntent().getStringArrayListExtra("players");
            if (intentPlayers != null && !intentPlayers.isEmpty()) {
                realPlayers.addAll(intentPlayers);
            } else {
                if (myUsername != null) {
                    realPlayers.add(myUsername);
                }
            }

            setupNetworkListener();
            refreshPlayerList();
            totalPlayers = realPlayers.size();
            updateVoteCount();
            updateGamePhaseDisplay();

            setupButtons();
        } catch (Exception e) {
            System.err.println("❌ ERROR in onCreate: " + e.getMessage());
            e.printStackTrace();
            Toast.makeText(this, "Error initializing game", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private void setupButtons() {
        btnVoteNight.setOnClickListener(v -> {
            try {
                if (!gamePhase.equals("DAY")) {
                    Toast.makeText(this, "Voting only during day phase!", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (hasVoted) {
                    Toast.makeText(this, "You already voted to end day!", Toast.LENGTH_SHORT).show();
                    return;
                }

                hasVoted = true;

                // Send vote in background thread
                new Thread(() -> {
                    try {
                        if (isHost) {
                            if (!playersWhoVoted.contains(myUsername)) {
                                playersWhoVoted.add(myUsername);
                                voteCount++;
                            }
                            // Broadcast to all clients
                            NetworkManager.getInstance().broadcast("VOTE_END_DAY", myUsername);
                            mainHandler.post(this::updateVoteCount);
                            broadcastVoteCount();

                            if (voteCount >= totalPlayers) {
                                mainHandler.post(() -> {
                                    transitionToNight();
                                    new Thread(() -> {
                                        try {
                                            NetworkManager.getInstance().broadcast("TRANSITION_TO_NIGHT", "");
                                        } catch (Exception e) {
                                            e.printStackTrace();
                                        }
                                    }).start();
                                });
                            }
                        } else {
                            // Clients just send, don't count locally
                            NetworkManager.getInstance().sendMessage("VOTE_END_DAY", myUsername);
                        }
                    } catch (Exception e) {
                        System.err.println("❌ Error sending VOTE_END_DAY: " + e.getMessage());
                        e.printStackTrace();
                    }
                }).start();

                Toast.makeText(this, "You voted to end the day!", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                System.err.println("❌ ERROR in btnVoteNight: " + e.getMessage());
                e.printStackTrace();
                Toast.makeText(GameActivity.this, "Error voting", Toast.LENGTH_SHORT).show();
            }
        });

        btnSkip.setOnClickListener(v -> {
            try {
                if (!gamePhase.equals("DAY")) {
                    Toast.makeText(this, "Can only skip during day phase!", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (hasVoted) {
                    Toast.makeText(this, "You already voted!", Toast.LENGTH_SHORT).show();
                    return;
                }

                hasVoted = true;

                // Send vote in background thread
                new Thread(() -> {
                    try {
                        if (isHost) {
                            if (!playersWhoVoted.contains(myUsername)) {
                                playersWhoVoted.add(myUsername);
                                voteCount++;
                            }
                            // Broadcast to all clients
                            NetworkManager.getInstance().broadcast("VOTE_SKIP", myUsername);
                            mainHandler.post(this::updateVoteCount);
                            broadcastVoteCount();

                            if (voteCount >= totalPlayers) {
                                mainHandler.post(() -> {
                                    transitionToNight();
                                    new Thread(() -> {
                                        try {
                                            NetworkManager.getInstance().broadcast("TRANSITION_TO_NIGHT", "");
                                        } catch (Exception e) {
                                            e.printStackTrace();
                                        }
                                    }).start();
                                });
                            }
                        } else {
                            // Clients just send, don't count locally
                            NetworkManager.getInstance().sendMessage("VOTE_SKIP", myUsername);
                        }
                    } catch (Exception e) {
                        System.err.println("❌ Error sending VOTE_SKIP: " + e.getMessage());
                        e.printStackTrace();
                    }
                }).start();

                Toast.makeText(this, "You voted to skip!", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                System.err.println("❌ ERROR in btnSkip: " + e.getMessage());
                e.printStackTrace();
                Toast.makeText(GameActivity.this, "Error voting", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setupNetworkListener() {
        gameListener = (type, data) -> {
            if (!isActivityActive) {
                System.out.println("⚠️ Activity not active, ignoring message: " + type);
                return;
            }

            mainHandler.post(() -> {
                try {
                    if (isDestroyed() || isFinishing()) {
                        System.out.println("⚠️ Activity destroyed, ignoring message: " + type);
                        return;
                    }

                    if (type == null || data == null) {
                        System.err.println("❌ NULL type or data received");
                        return;
                    }

                    System.out.println("🎮 Processing message: type=" + type + ", data=" + data);

                    switch (type) {
                        case "JOIN":
                            handleJoin(data);
                            break;
                        case "VOTE_ELIMINATE":
                            handleVoteEliminate(data);
                            break;
                        case "VOTE_END_DAY":
                            handleVoteEndDay(data);
                            break;
                        case "VOTE_SKIP":
                            handleVoteSkip(data);
                            break;
                        case "VOTE_COUNT_UPDATE":
                            handleVoteCountUpdate(data);
                            break;
                        case "TRANSITION_TO_NIGHT":
                            transitionToNight();
                            break;
                        case "PLAYER_ELIMINATED":
                            handlePlayerEliminated(data);
                            break;
                        default:
                            System.out.println("⚠️ Unknown message type: " + type);
                    }
                } catch (Exception e) {
                    System.err.println("❌ ERROR in message handler: " + e.getMessage());
                    e.printStackTrace();
                }
            });
        };

        try {
            NetworkManager.getInstance().setMessageListener(gameListener);
        } catch (Exception e) {
            System.err.println("❌ ERROR setting listener: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void handleJoin(String data) {
        if (!realPlayers.contains(data)) {
            realPlayers.add(data);
            totalPlayers = realPlayers.size();
            refreshPlayerList();
            updateVoteCount();
            Toast.makeText(GameActivity.this, data + " joined the game!", Toast.LENGTH_SHORT).show();
        }
    }

    private void handleVoteEliminate(String data) {
        try {
            String[] parts = data.split("\\|");
            String voter = parts[0];
            String target = parts.length > 1 ? parts[1] : "unknown";

            if (playerVotedFor.containsKey(voter)) {
                String oldTarget = playerVotedFor.get(voter);
                int currentVotes = eliminationVotes.getOrDefault(oldTarget, 0);
                eliminationVotes.put(oldTarget, Math.max(0, currentVotes - 1));
            }

            playerVotedFor.put(voter, target);
            eliminationVotes.put(target, eliminationVotes.getOrDefault(target, 0) + 1);

            Toast.makeText(GameActivity.this, voter + " voted to eliminate " + target, Toast.LENGTH_SHORT).show();
            refreshPlayerList();
        } catch (Exception e) {
            System.err.println("❌ ERROR in handleVoteEliminate: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void handleVoteEndDay(String data) {
        try {
            if (isHost) {
                // Host counts ALL votes including from other players - but only ONCE per player
                if (!data.equals(myUsername) && !playersWhoVoted.contains(data)) {
                    playersWhoVoted.add(data);
                    voteCount++;
                    updateVoteCount();
                    broadcastVoteCount();
                    Toast.makeText(GameActivity.this, data + " voted to end the day!", Toast.LENGTH_SHORT).show();

                    if (voteCount >= totalPlayers) {
                        mainHandler.post(() -> {
                            transitionToNight();
                            new Thread(() -> {
                                try {
                                    NetworkManager.getInstance().broadcast("TRANSITION_TO_NIGHT", "");
                                } catch (Exception e) {
                                    e.printStackTrace();
                                }
                            }).start();
                        });
                    }
                }
            } else {
                // Clients just display and wait for transition signal
                Toast.makeText(GameActivity.this, data + " voted to end the day!", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            System.err.println("❌ ERROR in handleVoteEndDay: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void handleVoteSkip(String data) {
        try {
            if (isHost) {
                // Host counts ALL votes including from other players - but only ONCE per player
                if (!data.equals(myUsername) && !playersWhoVoted.contains(data)) {
                    playersWhoVoted.add(data);
                    voteCount++;
                    updateVoteCount();
                    broadcastVoteCount();
                    Toast.makeText(GameActivity.this, data + " voted to skip!", Toast.LENGTH_SHORT).show();

                    if (voteCount >= totalPlayers) {
                        mainHandler.post(() -> {
                            transitionToNight();
                            new Thread(() -> {
                                try {
                                    NetworkManager.getInstance().broadcast("TRANSITION_TO_NIGHT", "");
                                } catch (Exception e) {
                                    e.printStackTrace();
                                }
                            }).start();
                        });
                    }
                }
            } else {
                // Clients just display and wait for transition signal
                Toast.makeText(GameActivity.this, data + " voted to skip!", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            System.err.println("❌ ERROR in handleVoteSkip: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void handleVoteCountUpdate(String data) {
        try {
            String[] parts = data.split("\\|");
            int newVoteCount = Integer.parseInt(parts[0]);
            int total = Integer.parseInt(parts[1]);

            voteCount = newVoteCount;
            totalPlayers = total;
            updateVoteCount();
        } catch (Exception e) {
            System.err.println("❌ ERROR in handleVoteCountUpdate: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void handlePlayerEliminated(String data) {
        try {
            if (realPlayers.contains(data)) {
                realPlayers.remove(data);
                totalPlayers = realPlayers.size();
                Toast.makeText(GameActivity.this, "💀 " + data + " has been eliminated!", Toast.LENGTH_LONG).show();
                refreshPlayerList();
            }
        } catch (Exception e) {
            System.err.println("❌ ERROR in handlePlayerEliminated: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void broadcastVoteCount() {
        if (isHost) {
            new Thread(() -> {
                try {
                    NetworkManager.getInstance().broadcast("VOTE_COUNT_UPDATE", voteCount + "|" + totalPlayers);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }).start();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        isActivityActive = true;
        System.out.println("🎮 GameActivity STARTED - listener active");
    }

    @Override
    protected void onResume() {
        super.onResume();
        isActivityActive = true;
        System.out.println("🎮 GameActivity RESUMED - listener active");
    }

    @Override
    protected void onPause() {
        super.onPause();
        isActivityActive = false;
        System.out.println("🎮 GameActivity PAUSED - listener disabled");
    }

    @Override
    protected void onStop() {
        super.onStop();
        isActivityActive = false;
        System.out.println("🎮 GameActivity STOPPED - listener disabled");
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        isActivityActive = false;
        try {
            NetworkManager.getInstance().setMessageListener(null);
            System.out.println("🎮 GameActivity DESTROYED - listener cleared");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void transitionToNight() {
        try {
            gamePhase = "NIGHT";
            updateGamePhaseDisplay();
            hasVoted = false;
            voteCount = 0;
            playersWhoVoted.clear();
            btnVoteNight.setEnabled(false);
            btnSkip.setEnabled(false);

            if (!eliminationVotes.isEmpty()) {
                String mostVotedPlayer = eliminationVotes.entrySet().stream()
                        .max(Map.Entry.comparingByValue())
                        .map(Map.Entry::getKey)
                        .orElse(null);

                if (mostVotedPlayer != null && realPlayers.contains(mostVotedPlayer)) {
                    realPlayers.remove(mostVotedPlayer);
                    totalPlayers = realPlayers.size();
                    Toast.makeText(this, "💀 " + mostVotedPlayer + " has been eliminated!", Toast.LENGTH_LONG).show();

                    new Thread(() -> {
                        try {
                            if (isHost) {
                                NetworkManager.getInstance().broadcast("PLAYER_ELIMINATED", mostVotedPlayer);
                            } else {
                                NetworkManager.getInstance().sendMessage("PLAYER_ELIMINATED", mostVotedPlayer);
                            }
                        } catch (Exception e) {
                            System.err.println("❌ Error broadcasting elimination: " + e.getMessage());
                            e.printStackTrace();
                        }
                    }).start();
                }
            }

            eliminationVotes.clear();
            playerVotedFor.clear();

            refreshPlayerList();
            Toast.makeText(this, "🌙 Day phase ended! Entering NIGHT PHASE 🌙", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            System.err.println("❌ ERROR in transitionToNight: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void refreshPlayerList() {
        try {
            playersContainer.removeAllViews();

            for (String player : realPlayers) {
                String displayName = player;
                boolean isMe = player.equals(myUsername);

                if (isMe) {
                    displayName += isHost ? " (You - Host)" : " (You)";
                }

                int votes = eliminationVotes.getOrDefault(player, 0);
                if (gamePhase.equals("DAY") && votes > 0) {
                    displayName += " [" + votes + " 🗳️]";
                }

                addPlayerWithEliminateButton(displayName, player, isMe);
            }
        } catch (Exception e) {
            System.err.println("❌ ERROR in refreshPlayerList: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void addPlayerWithEliminateButton(String displayName, String playerName, boolean isMe) {
        try {
            LinearLayout playerRow = new LinearLayout(this);
            playerRow.setOrientation(LinearLayout.HORIZONTAL);
            playerRow.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));
            playerRow.setBackgroundColor(0xFF333333);

            LinearLayout.LayoutParams rowParams = (LinearLayout.LayoutParams) playerRow.getLayoutParams();
            rowParams.setMargins(0, 0, 0, 8);

            Button btnPlayer = new Button(this);
            btnPlayer.setText(displayName);
            btnPlayer.setTextSize(16);
            btnPlayer.setAllCaps(false);
            LinearLayout.LayoutParams playerParams = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 0.7f);
            playerParams.setMargins(0, 8, 4, 8);
            btnPlayer.setLayoutParams(playerParams);
            playerRow.addView(btnPlayer);

            Button btnAction = new Button(this);
            btnAction.setTextSize(14);
            btnAction.setAllCaps(false);
            LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 0.3f);
            actionParams.setMargins(4, 8, 0, 8);
            btnAction.setLayoutParams(actionParams);

            if (gamePhase.equals("DAY") && !isMe) {
                btnAction.setText("Vote Out");
                btnAction.setBackgroundColor(0xFFFF9800);
                btnAction.setVisibility(LinearLayout.VISIBLE);

                btnAction.setOnClickListener(v -> {
                    try {
                        Toast.makeText(GameActivity.this, "You voted to eliminate " + playerName + "! 🗳️", Toast.LENGTH_SHORT).show();
                        String voteMessage = myUsername + "|" + playerName;

                        // Send vote in background thread
                        new Thread(() -> {
                            try {
                                if (isHost) {
                                    NetworkManager.getInstance().broadcast("VOTE_ELIMINATE", voteMessage);
                                } else {
                                    NetworkManager.getInstance().sendMessage("VOTE_ELIMINATE", voteMessage);
                                }
                            } catch (Exception e) {
                                System.err.println("❌ Error sending vote: " + e.getMessage());
                                e.printStackTrace();
                            }
                        }).start();

                        btnAction.setEnabled(false);
                        btnAction.setAlpha(0.5f);
                    } catch (Exception e) {
                        System.err.println("❌ Error in vote click: " + e.getMessage());
                        e.printStackTrace();
                        Toast.makeText(GameActivity.this, "Error sending vote", Toast.LENGTH_SHORT).show();
                    }
                });
            } else if (gamePhase.equals("NIGHT") && !isMe) {
                btnAction.setText("Eliminate");
                btnAction.setBackgroundColor(0xFFFF6B6B);
                btnAction.setVisibility(LinearLayout.VISIBLE);

                btnAction.setOnClickListener(v -> {
                    try {
                        Toast.makeText(GameActivity.this, "You voted to eliminate " + playerName + "! 🔫", Toast.LENGTH_SHORT).show();
                        String voteMessage = myUsername + "|" + playerName;

                        // Send vote in background thread
                        new Thread(() -> {
                            try {
                                if (isHost) {
                                    NetworkManager.getInstance().broadcast("VOTE_ELIMINATE", voteMessage);
                                } else {
                                    NetworkManager.getInstance().sendMessage("VOTE_ELIMINATE", voteMessage);
                                }
                            } catch (Exception e) {
                                System.err.println("❌ Error sending vote: " + e.getMessage());
                                e.printStackTrace();
                            }
                        }).start();

                        btnAction.setEnabled(false);
                        btnAction.setAlpha(0.5f);
                    } catch (Exception e) {
                        System.err.println("❌ Error in vote click: " + e.getMessage());
                        e.printStackTrace();
                        Toast.makeText(GameActivity.this, "Error sending vote", Toast.LENGTH_SHORT).show();
                    }
                });
            } else {
                btnAction.setVisibility(LinearLayout.GONE);
            }

            playerRow.addView(btnAction);
            playersContainer.addView(playerRow);
        } catch (Exception e) {
            System.err.println("❌ ERROR in addPlayerWithEliminateButton: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void updateVoteCount() {
        try {
            if (gamePhase.equals("DAY")) {
                tvVoteCount.setText("Votes to End Day: " + voteCount + " / " + totalPlayers);
            } else {
                tvVoteCount.setText("🌙 NIGHT PHASE - Mafia votes");
            }
        } catch (Exception e) {
            System.err.println("❌ ERROR in updateVoteCount: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void updateGamePhaseDisplay() {
        try {
            tvGamePhase.setText("Phase: " + gamePhase);
            if (gamePhase.equals("DAY")) {
                tvGamePhase.setTextColor(0xFFFFD700);
                btnVoteNight.setText("☀️ END DAY");
                btnVoteNight.setEnabled(true);
                btnSkip.setEnabled(true);
            } else {
                tvGamePhase.setTextColor(0xFF4169E1);
                btnVoteNight.setText("🌙 END NIGHT");
            }
        } catch (Exception e) {
            System.err.println("❌ ERROR in updateGamePhaseDisplay: " + e.getMessage());
            e.printStackTrace();
        }
    }
}