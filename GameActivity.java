package com.example.mafia;

import android.app.AlertDialog;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.CheckBox;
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
    private LinearLayout nightActionsContainer;
    private TextView tvMyUsername;
    private TextView tvGamePhase;
    private TextView tvVoteCount;
    private TextView tvMyRole;
    private Button btnSkip;

    private int voteCount = 0;
    private int totalPlayers = 0;
    private boolean hasVoted = false;
    private boolean hasActed = false;
    private String myUsername;
    private boolean isHost;
    private String gamePhase = "DAY";
    private Role myRole = Role.TOWN;

    private int actionsCompletedNight = 0;
    private int totalRolesWithActions = 0;
    private boolean nightPhaseProcessing = false;
    private static final int NIGHT_PHASE_DURATION = 15000; // 15 seconds max

    private List<String> realPlayers = new ArrayList<>();
    private Map<String, Role> playerRoles = new HashMap<>();
    private List<String> playersWhoVoted = new ArrayList<>();
    private Map<String, Integer> eliminationVotes = new HashMap<>();
    private Map<String, String> playerVotedFor = new HashMap<>();
    private Map<String, String> mafiaKillVotes = new HashMap<>();
    private String doctorProtectedPlayer = null;
    private String mafiaTargetForKill = null;
    private String ladySilencedPlayer = null;

    // Reporter variables
    private List<String> reporterSelectedPlayers = new ArrayList<>();
    private String reporterInvestigationResult = null;
    private String reporterPlayer1 = null;
    private String reporterPlayer2 = null;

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
            btnSkip = findViewById(R.id.btn_skip);

            // New UI elements
            tvMyRole = new TextView(this);
            tvMyRole.setTextSize(18);
            tvMyRole.setTextColor(0xFF4CAF50);

            nightActionsContainer = new LinearLayout(this);
            nightActionsContainer.setOrientation(LinearLayout.VERTICAL);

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

            // Assign roles if host
            if (isHost) {
                assignRoles();
            }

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

    private void assignRoles() {
        // Assign roles: 1 Mafia, 1 Doctor, 1 Lady, 1 Reporter, rest Town
        List<Role> roles = new ArrayList<>();
        int mafiaCount=0;
        int doctorCount=0;
        int ladyCount=0;
        int reporterCount=0;
        if(totalPlayers <=6){
             mafiaCount = 1;
             doctorCount = 1;
             ladyCount = 1;
             reporterCount = 1;
        }

        for (int i = 0; i < mafiaCount; i++) {
            roles.add(Role.MAFIA);
        }
        for (int i = 0; i < doctorCount; i++) {
            roles.add(Role.DOCTOR);
        }
        for (int i = 0; i < ladyCount; i++) {
            roles.add(Role.LADY);
        }
        for (int i = 0; i < reporterCount; i++) {
            roles.add(Role.REPORTER);
        }
        while (roles.size() < totalPlayers) {
            roles.add(Role.TOWN);
        }

        // Shuffle roles
        java.util.Collections.shuffle(roles);

        // Assign roles to players
        for (int i = 0; i < realPlayers.size(); i++) {
            String player = realPlayers.get(i);
            Role role = roles.get(i);
            playerRoles.put(player, role);

            if (player.equals(myUsername)) {
                myRole = role;
            }

            // Send role to player
            NetworkManager.getInstance().broadcast("ASSIGN_ROLE", player + "|" + role.getName());
            System.out.println("📋 Assigned " + role.getName() + " to " + player);
        }

        updateRoleDisplay();
    }

    private void updateRoleDisplay() {
        String roleText = "Your Role: " + myRole.getName();
        tvMyRole.setText(roleText);
        tvMyRole.setTextColor(myRole.getColor());
    }

    private void setupButtons() {
        btnSkip.setOnClickListener(v -> {
            try {
                if (!gamePhase.equals("DAY")) {
                    Toast.makeText(this, "Can only skip during day phase!", Toast.LENGTH_SHORT).show();
                    return;
                }
                // Check if player is silenced
                if (ladySilencedPlayer != null && ladySilencedPlayer.equals(myUsername)) {
                    showCannotVoteDialog();
                    return;
                }
                if (hasVoted) {
                    Toast.makeText(this, "You already voted!", Toast.LENGTH_SHORT).show();
                    return;
                }

                hasVoted = true;

                new Thread(() -> {
                    try {
                        if (isHost) {
                            if (!playersWhoVoted.contains(myUsername)) {
                                playersWhoVoted.add(myUsername);
                                voteCount++;
                            }
                            NetworkManager.getInstance().broadcast("VOTE_SKIP", myUsername);
                            mainHandler.post(this::updateVoteCount);
                            broadcastVoteCountWithMaxVotes();

                            // Calculate max votes needed
                            int maxVotes = getMaxVotesNeeded();
                            if (voteCount >= maxVotes) {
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

    private int getMaxVotesNeeded() {
        // If someone is silenced, they can't vote, so max needed is totalPlayers - 1
        if (ladySilencedPlayer != null && !ladySilencedPlayer.isEmpty()) {
            return totalPlayers - 1;
        }
        return totalPlayers;
    }

    private void showSilencedDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setMessage("Don't say a word, the Lady has silenced you.")
                .setPositiveButton("Ok", (dialog, id) -> {
                    dialog.dismiss();
                })
                .show();
    }

    private void showCannotVoteDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setMessage("You are silenced and can't vote this round.")
                .setPositiveButton("Ok", (dialog, id) -> {
                    dialog.dismiss();
                })
                .show();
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
                        case "ASSIGN_ROLE":
                            handleAssignRole(data);
                            break;
                        case "JOIN":
                            handleJoin(data);
                            break;
                        case "VOTE_ELIMINATE":
                            handleVoteEliminate(data);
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
                        case "MAFIA_KILL_VOTE":
                            handleMafiaKillVote(data);
                            break;
                        case "DOCTOR_PROTECT":
                            handleDoctorProtect(data);
                            break;
                        case "DETECTIVE_INVESTIGATE":
                            handleDetectiveInvestigate(data);
                            break;
                        case "LADY_SILENCE":
                            handleLadySilence(data);
                            break;
                        case "UPDATE_SILENCED":
                            handleUpdateSilenced(data);
                            break;
                        case "REPORTER_CHECK":
                            handleReporterCheck(data);
                            break;
                        case "NIGHT_PHASE_END":
                            handleNightPhaseEnd();
                            break;
                        case "PLAYER_ELIMINATED":
                            handlePlayerEliminated(data);
                            break;
                        case "TRANSITION_TO_DAY":
                            handleTransitionToDay();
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

    private void handleAssignRole(String data) {
        try {
            String[] parts = data.split("\\|");
            String player = parts[0];
            String roleStr = parts.length > 1 ? parts[1] : "TOWN";

            Role role = Role.fromString(roleStr);
            playerRoles.put(player, role);

            if (player.equals(myUsername)) {
                myRole = role;
                updateRoleDisplay();
                Toast.makeText(GameActivity.this, "You are: " + myRole.getName() + " - " + myRole.getDescription(), Toast.LENGTH_LONG).show();
            }
        } catch (Exception e) {
            System.err.println("❌ ERROR in handleAssignRole: " + e.getMessage());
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

    private void handleVoteSkip(String data) {
        try {
            if (isHost) {
                if (!data.equals(myUsername) && !playersWhoVoted.contains(data)) {
                    playersWhoVoted.add(data);
                    voteCount++;
                    updateVoteCount();
                    broadcastVoteCountWithMaxVotes();
                    Toast.makeText(GameActivity.this, data + " voted to skip!", Toast.LENGTH_SHORT).show();

                    // Calculate max votes needed
                    int maxVotes = getMaxVotesNeeded();
                    if (voteCount >= maxVotes) {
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
            int maxNeeded = Integer.parseInt(parts[2]);

            voteCount = newVoteCount;
            totalPlayers = total;
            updateVoteCount();
        } catch (Exception e) {
            System.err.println("❌ ERROR in handleVoteCountUpdate: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void handleMafiaKillVote(String data) {
        try {
            String[] parts = data.split("\\|");
            String voter = parts[0];
            String target = parts.length > 1 ? parts[1] : "unknown";

            mafiaKillVotes.put(voter, target);

            if (isHost) {
                // Count mafia votes and decide on target
                if (mafiaKillVotes.size() >= Math.ceil(getMafiaCount() / 2.0)) {
                    // Majority reached, determine most voted
                    Map<String, Integer> voteCountMap = new HashMap<>();
                    for (String vote : mafiaKillVotes.values()) {
                        voteCountMap.put(vote, voteCountMap.getOrDefault(vote, 0) + 1);
                    }
                    mafiaTargetForKill = voteCountMap.entrySet().stream()
                            .max(Map.Entry.comparingByValue())
                            .map(Map.Entry::getKey)
                            .orElse(null);

                    Toast.makeText(GameActivity.this, "🔪 Mafia has decided on target!", Toast.LENGTH_SHORT).show();
                }

                actionsCompletedNight++;
                checkNightPhaseCompletion();
            }
        } catch (Exception e) {
            System.err.println("❌ ERROR in handleMafiaKillVote: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void handleDoctorProtect(String data) {
        try {
            String[] parts = data.split("\\|");
            String doctor = parts[0];
            String protected_player = parts.length > 1 ? parts[1] : "none";

            if (doctor.equals(myUsername) || isHost) {
                doctorProtectedPlayer = protected_player;
                Toast.makeText(GameActivity.this, "🏥 Doctor has protected " + protected_player, Toast.LENGTH_SHORT).show();
            }

            if (isHost) {
                actionsCompletedNight++;
                checkNightPhaseCompletion();
            }
        } catch (Exception e) {
            System.err.println("❌ ERROR in handleDoctorProtect: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void handleDetectiveInvestigate(String data) {
        try {
            String[] parts = data.split("\\|");
            String detective = parts[0];
            String target = parts.length > 1 ? parts[1] : "unknown";

            if (isHost) {
                actionsCompletedNight++;
                checkNightPhaseCompletion();
            }
        } catch (Exception e) {
            System.err.println("❌ ERROR in handleDetectiveInvestigate: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void handleLadySilence(String data) {
        try {
            String[] parts = data.split("\\|");
            String lady = parts[0];
            String silenced_player = parts.length > 1 ? parts[1] : "none";

            // Broadcast to ALL players who is silenced
            ladySilencedPlayer = silenced_player;
            
            // Show toast to everyone
            Toast.makeText(GameActivity.this, "🤐 Lady has silenced " + silenced_player, Toast.LENGTH_SHORT).show();

            // If I'm the silenced player, show a special dialog
            if (silenced_player.equals(myUsername)) {
                showSilencedDialog();
            }

            if (isHost) {
                actionsCompletedNight++;
                checkNightPhaseCompletion();
                // Broadcast to all players about the silenced status
                broadcastSilencedStatus(silenced_player);
            }
            
            // Update player list to show silenced status
            refreshPlayerList();
        } catch (Exception e) {
            System.err.println("❌ ERROR in handleLadySilence: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void handleUpdateSilenced(String data) {
        try {
            // This handler receives the silenced player info from host
            ladySilencedPlayer = data;
            
            // Show notification to all players
            Toast.makeText(GameActivity.this, "🤐 Someone has been silenced!", Toast.LENGTH_SHORT).show();
            
            // If I'm the silenced player, show the dialog
            if (data.equals(myUsername)) {
                showSilencedDialog();
            }
            
            // Update player list to reflect silenced status
            refreshPlayerList();
        } catch (Exception e) {
            System.err.println("❌ ERROR in handleUpdateSilenced: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void handleReporterCheck(String data) {
        try {
            String[] parts = data.split("\\|");
            String reporter = parts[0];
            String player1 = parts.length > 1 ? parts[1] : "unknown";
            String player2 = parts.length > 2 ? parts[2] : "unknown";
            String result = parts.length > 3 ? parts[3] : "unknown";

            // Store result for reporter
            if (reporter.equals(myUsername)) {
                reporterPlayer1 = player1;
                reporterPlayer2 = player2;
                reporterInvestigationResult = result;
            }

            if (isHost) {
                actionsCompletedNight++;
                checkNightPhaseCompletion();
            }
        } catch (Exception e) {
            System.err.println("❌ ERROR in handleReporterCheck: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void handleNightPhaseEnd() {
        mainHandler.post(this::endNightPhase);
    }

    private void handleTransitionToDay() {
        try {
            gamePhase = "DAY";
            updateGamePhaseDisplay();
            refreshPlayerList();
            Toast.makeText(this, "☀️ MORNING! Back to DAY PHASE ☀️", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            System.err.println("❌ ERROR in handleTransitionToDay: " + e.getMessage());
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

    private int getMafiaCount() {
        int count = 0;
        for (Role role : playerRoles.values()) {
            if (role.isKiller()) count++;
        }
        return count;
    }

    private void broadcastVoteCountWithMaxVotes() {
        if (isHost) {
            new Thread(() -> {
                try {
                    int maxVotes = getMaxVotesNeeded();
                    NetworkManager.getInstance().broadcast("VOTE_COUNT_UPDATE", voteCount + "|" + totalPlayers + "|" + maxVotes);
                    System.out.println("📊 Broadcasted votes: " + voteCount + " / " + maxVotes);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }).start();
        }
    }

    private void broadcastSilencedStatus(String silencedPlayer) {
        if (isHost) {
            new Thread(() -> {
                try {
                    NetworkManager.getInstance().broadcast("UPDATE_SILENCED", silencedPlayer);
                    System.out.println("🤐 Broadcasted silenced player: " + silencedPlayer);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }).start();
        }
    }

    private void checkNightPhaseCompletion() {
        if (isHost && gamePhase.equals("NIGHT")) {
            // Count how many players have special roles that are still alive
            int killersCount = 0;
            int protectorsCount = 0;
            int detectivesCount = 0;
            int silencersCount = 0;
            int reportersCount = 0;

            for (String player : realPlayers) {
                Role role = playerRoles.get(player);
                if (role != null) {
                    if (role.isKiller()) killersCount++;
                    if (role.isProtector()) protectorsCount++;
                    if (role.getName().equals("DETECTIVE")) detectivesCount++;
                    if (role.isSilencer()) silencersCount++;
                    if (role.isReporter()) reportersCount++;
                }
            }

            totalRolesWithActions = killersCount + protectorsCount + detectivesCount + silencersCount + reportersCount;

            System.out.println("🎯 Actions completed: " + actionsCompletedNight + " / " + totalRolesWithActions);

            // If all have acted or no one has special roles, end night
            if (actionsCompletedNight >= totalRolesWithActions || totalRolesWithActions == 0) {
                endNightPhase();
            }
        }
    }

    private void endNightPhase() {
        try {
            if (nightPhaseProcessing) return;
            nightPhaseProcessing = true;

            // Process night phase results
            if (mafiaTargetForKill != null && !mafiaTargetForKill.equals(doctorProtectedPlayer)) {
                // Mafia kill successful
                if (realPlayers.contains(mafiaTargetForKill)) {
                    realPlayers.remove(mafiaTargetForKill);
                    totalPlayers = realPlayers.size();

                    mainHandler.post(() -> {
                        Toast.makeText(this, "💀 " + mafiaTargetForKill + " was killed by Mafia!", Toast.LENGTH_LONG).show();
                    });

                    new Thread(() -> {
                        try {
                            NetworkManager.getInstance().broadcast("PLAYER_ELIMINATED", mafiaTargetForKill);
                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                    }).start();
                }
            } else if (mafiaTargetForKill != null) {
                mainHandler.post(() -> {
                    Toast.makeText(this, "🏥 " + mafiaTargetForKill + " was protected by Doctor!", Toast.LENGTH_LONG).show();
                });
            }

            // Reset for next day - DO NOT RESET SILENCED PLAYER (persists across day phases)
            // RESET Reporter results at end of day
            mafiaKillVotes.clear();
            mafiaTargetForKill = null;
            doctorProtectedPlayer = null;
            // ladySilencedPlayer is NOT reset - it persists to the next day phase
            reporterInvestigationResult = null;
            reporterPlayer1 = null;
            reporterPlayer2 = null;
            reporterSelectedPlayers.clear();
            actionsCompletedNight = 0;
            totalRolesWithActions = 0;
            hasActed = false;
            hasVoted = false;
            voteCount = 0;
            playersWhoVoted.clear();
            eliminationVotes.clear();
            playerVotedFor.clear();
            nightPhaseProcessing = false;

            mainHandler.post(() -> {
                gamePhase = "DAY";
                updateGamePhaseDisplay();
                refreshPlayerList();
                btnSkip.setEnabled(true);
                Toast.makeText(this, "☀️ MORNING! Back to DAY PHASE ☀️", Toast.LENGTH_LONG).show();
            });

            new Thread(() -> {
                try {
                    NetworkManager.getInstance().broadcast("TRANSITION_TO_DAY", "");
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }).start();
        } catch (Exception e) {
            System.err.println("❌ ERROR in endNightPhase: " + e.getMessage());
            e.printStackTrace();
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
            hasActed = false;
            btnSkip.setEnabled(false);

            // Handle day phase eliminations
            if (!eliminationVotes.isEmpty()) {
                String mostVotedPlayer = eliminationVotes.entrySet().stream()
                        .max(Map.Entry.comparingByValue())
                        .map(Map.Entry::getKey)
                        .orElse(null);

                if (mostVotedPlayer != null && realPlayers.contains(mostVotedPlayer)) {
                    realPlayers.remove(mostVotedPlayer);
                    totalPlayers = realPlayers.size();
                    Toast.makeText(this, "💀 " + mostVotedPlayer + " was eliminated by vote!", Toast.LENGTH_LONG).show();

                    new Thread(() -> {
                        try {
                            NetworkManager.getInstance().broadcast("PLAYER_ELIMINATED", mostVotedPlayer);
                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                    }).start();
                }
            }

            eliminationVotes.clear();
            playerVotedFor.clear();

            refreshPlayerList();

            // Show night actions based on role
            if (myRole.isKiller()) {
                showMafiaKillOptions();
            } else if (myRole.isProtector()) {
                showDoctorProtectOptions();
            } else if (myRole.getName().equals("DETECTIVE")) {
                showDetectiveInvestigateOptions();
            } else if (myRole.isSilencer()) {
                showLadySilenceOptions();
            } else if (myRole.isReporter()) {
                showReporterCheckOptions();
            }

            // Initialize action counter for this night
            actionsCompletedNight = 0;
            totalRolesWithActions = 0;
            nightPhaseProcessing = false;

            Toast.makeText(this, "🌙 NIGHT PHASE - Special roles take action!", Toast.LENGTH_LONG).show();

            // Start timer for auto-transition if no actions taken
            mainHandler.postDelayed(() -> {
                if (gamePhase.equals("NIGHT")) {
                    System.out.println("⏰ Night phase timeout - auto transitioning to day");
                    endNightPhase();
                }
            }, NIGHT_PHASE_DURATION);
        } catch (Exception e) {
            System.err.println("❌ ERROR in transitionToNight: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void showMafiaKillOptions() {
        try {
            nightActionsContainer.removeAllViews();

            LinearLayout header = new LinearLayout(this);
            header.setOrientation(LinearLayout.VERTICAL);
            TextView title = new TextView(this);
            title.setText("🔪 Choose who to KILL:");
            title.setTextSize(18);
            title.setTextColor(0xFFFF0000);
            header.addView(title);
            nightActionsContainer.addView(header);

            for (String player : realPlayers) {
                if (!player.equals(myUsername)) {
                    Button btn = new Button(this);
                    btn.setText("Kill " + player);
                    btn.setBackgroundColor(0xFFFF6B6B);
                    btn.setOnClickListener(v -> {
                        Toast.makeText(GameActivity.this, "You voted to kill " + player, Toast.LENGTH_SHORT).show();
                        new Thread(() -> {
                            try {
                                NetworkManager.getInstance().broadcast("MAFIA_KILL_VOTE", myUsername + "|" + player);
                            } catch (Exception e) {
                                e.printStackTrace();
                            }
                        }).start();
                        hasActed = true;
                        btn.setEnabled(false);
                        btn.setAlpha(0.5f);
                    });
                    nightActionsContainer.addView(btn);
                }
            }

            playersContainer.addView(nightActionsContainer);
        } catch (Exception e) {
            System.err.println("❌ ERROR in showMafiaKillOptions: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void showDoctorProtectOptions() {
        try {
            nightActionsContainer.removeAllViews();

            LinearLayout header = new LinearLayout(this);
            header.setOrientation(LinearLayout.VERTICAL);
            TextView title = new TextView(this);
            title.setText("🏥 Choose who to PROTECT:");
            title.setTextSize(18);
            title.setTextColor(0xFFFF9800);
            header.addView(title);
            nightActionsContainer.addView(header);

            for (String player : realPlayers) {
                Button btn = new Button(this);
                btn.setText("Protect " + player);
                btn.setBackgroundColor(0xFFFFD700);
                btn.setOnClickListener(v -> {
                    Toast.makeText(GameActivity.this, "You protected " + player, Toast.LENGTH_SHORT).show();
                    new Thread(() -> {
                        try {
                            NetworkManager.getInstance().broadcast("DOCTOR_PROTECT", myUsername + "|" + player);
                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                    }).start();
                    hasActed = true;
                    btn.setEnabled(false);
                    btn.setAlpha(0.5f);
                });
                nightActionsContainer.addView(btn);
            }

            playersContainer.addView(nightActionsContainer);
        } catch (Exception e) {
            System.err.println("❌ ERROR in showDoctorProtectOptions: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void showDetectiveInvestigateOptions() {
        try {
            nightActionsContainer.removeAllViews();

            LinearLayout header = new LinearLayout(this);
            header.setOrientation(LinearLayout.VERTICAL);
            TextView title = new TextView(this);
            title.setText("🔍 Choose who to INVESTIGATE:");
            title.setTextSize(18);
            title.setTextColor(0xFF2196F3);
            header.addView(title);
            nightActionsContainer.addView(header);

            for (String player : realPlayers) {
                if (!player.equals(myUsername)) {
                    Button btn = new Button(this);
                    btn.setText("Investigate " + player);
                    btn.setBackgroundColor(0xFF64B5F6);
                    btn.setOnClickListener(v -> {
                        // Get the role of investigated player (only host knows)
                        Role investigatedRole = playerRoles.get(player);
                        String roleInfo = investigatedRole != null ? investigatedRole.getName() : "UNKNOWN";

                        Toast.makeText(GameActivity.this, player + " is: " + roleInfo, Toast.LENGTH_LONG).show();

                        new Thread(() -> {
                            try {
                                NetworkManager.getInstance().broadcast("DETECTIVE_INVESTIGATE", myUsername + "|" + player);
                            } catch (Exception e) {
                                e.printStackTrace();
                            }
                        }).start();
                        hasActed = true;
                        btn.setEnabled(false);
                        btn.setAlpha(0.5f);
                    });
                    nightActionsContainer.addView(btn);
                }
            }

            playersContainer.addView(nightActionsContainer);
        } catch (Exception e) {
            System.err.println("❌ ERROR in showDetectiveInvestigateOptions: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void showLadySilenceOptions() {
        try {
            nightActionsContainer.removeAllViews();

            LinearLayout header = new LinearLayout(this);
            header.setOrientation(LinearLayout.VERTICAL);
            TextView title = new TextView(this);
            title.setText("🤐 Choose who to SILENCE:");
            title.setTextSize(18);
            title.setTextColor(0xFFFF1493);
            header.addView(title);
            nightActionsContainer.addView(header);

            for (String player : realPlayers) {
                Button btn = new Button(this);
                btn.setText("Silence " + player);
                btn.setBackgroundColor(0xFFFF69B4);
                btn.setOnClickListener(v -> {
                    Toast.makeText(GameActivity.this, "You silenced " + player, Toast.LENGTH_SHORT).show();
                    new Thread(() -> {
                        try {
                            NetworkManager.getInstance().broadcast("LADY_SILENCE", myUsername + "|" + player);
                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                    }).start();
                    hasActed = true;
                    btn.setEnabled(false);
                    btn.setAlpha(0.5f);
                });
                nightActionsContainer.addView(btn);
            }

            playersContainer.addView(nightActionsContainer);
        } catch (Exception e) {
            System.err.println("❌ ERROR in showLadySilenceOptions: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void showReporterCheckOptions() {
        try {
            nightActionsContainer.removeAllViews();

            LinearLayout header = new LinearLayout(this);
            header.setOrientation(LinearLayout.VERTICAL);
            TextView title = new TextView(this);
            title.setText("📋 Select 2 players to CHECK (max 2):");
            title.setTextSize(18);
            title.setTextColor(0xFF00BFFF);
            header.addView(title);
            nightActionsContainer.addView(header);

            // Add checkboxes for player selection
            for (String player : realPlayers) {
                if (!player.equals(myUsername)) {
                    CheckBox checkbox = new CheckBox(this);
                    checkbox.setText(player);
                    checkbox.setTextSize(16);
                    checkbox.setOnCheckedChangeListener((buttonView, isChecked) -> {
                        if (isChecked) {
                            if (reporterSelectedPlayers.size() < 2) {
                                reporterSelectedPlayers.add(player);
                            } else {
                                checkbox.setChecked(false);
                                Toast.makeText(GameActivity.this, "You can only select 2 players!", Toast.LENGTH_SHORT).show();
                            }
                        } else {
                            reporterSelectedPlayers.remove(player);
                        }
                    });
                    nightActionsContainer.addView(checkbox);
                }
            }

            // Add submit button
            Button btnSubmit = new Button(this);
            btnSubmit.setText("📤 SUBMIT");
            btnSubmit.setBackgroundColor(0xFF00BFFF);
            btnSubmit.setTextColor(0xFFFFFFFF);
            btnSubmit.setEnabled(false); // Initially disabled
            
            btnSubmit.setOnClickListener(v -> {
                if (reporterSelectedPlayers.size() == 2) {
                    String player1 = reporterSelectedPlayers.get(0);
                    String player2 = reporterSelectedPlayers.get(1);
                    
                    // Determine if they are on same team
                    Role role1 = playerRoles.get(player1);
                    Role role2 = playerRoles.get(player2);
                    
                    boolean isSameTeam = false;
                    if (role1 != null && role2 != null) {
                        boolean player1IsRedTeam = role1.isRedTeam();
                        boolean player2IsRedTeam = role2.isRedTeam();
                        isSameTeam = player1IsRedTeam == player2IsRedTeam;
                    }
                    
                    String result = isSameTeam ? "SAME_TEAM" : "DIFFERENT_TEAM";
                    reporterInvestigationResult = result;
                    
                    Toast.makeText(GameActivity.this, "✓ You checked " + player1 + " and " + player2, Toast.LENGTH_SHORT).show();
                    
                    new Thread(() -> {
                        try {
                            NetworkManager.getInstance().broadcast("REPORTER_CHECK", myUsername + "|" + player1 + "|" + player2 + "|" + result);
                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                    }).start();
                    
                    hasActed = true;
                    btnSubmit.setEnabled(false);
                    btnSubmit.setAlpha(0.5f);
                }
            });

            // Monitor checkbox selections to enable/disable submit button
            for (int i = 0; i < nightActionsContainer.getChildCount(); i++) {
                if (nightActionsContainer.getChildAt(i) instanceof CheckBox) {
                    CheckBox cb = (CheckBox) nightActionsContainer.getChildAt(i);
                    cb.setOnCheckedChangeListener((buttonView, isChecked) -> {
                        btnSubmit.setEnabled(reporterSelectedPlayers.size() == 2);
                        if (reporterSelectedPlayers.size() == 2) {
                            btnSubmit.setAlpha(1.0f);
                        } else {
                            btnSubmit.setAlpha(0.5f);
                        }
                    });
                }
            }

            nightActionsContainer.addView(btnSubmit);

            // Add result view button (shown after submission on DAY phase)
            Button btnViewResult = new Button(this);
            btnViewResult.setText("👁️ VIEW RESULT");
            btnViewResult.setBackgroundColor(0xFF6DB3F2);
            btnViewResult.setTextColor(0xFFFFFFFF);
            btnViewResult.setEnabled(false); // Only enabled during day phase
            
            btnViewResult.setOnClickListener(v -> {
                if (reporterInvestigationResult != null) {
                    String message = "Players checked: " + (reporterPlayer1 != null ? reporterPlayer1 : "?") + " and " + 
                                    (reporterPlayer2 != null ? reporterPlayer2 : "?") + "\n";
                    
                    if ("SAME_TEAM".equals(reporterInvestigationResult)) {
                        message += "✓ These players ARE on the same team";
                    } else {
                        message += "✗ These players are NOT on the same team";
                    }
                    
                    AlertDialog.Builder builder = new AlertDialog.Builder(GameActivity.this);
                    builder.setTitle("📋 Investigation Result")
                            .setMessage(message)
                            .setPositiveButton("Ok", (dialog, id) -> {
                                dialog.dismiss();
                            })
                            .show();
                } else {
                    Toast.makeText(GameActivity.this, "No investigation result yet", Toast.LENGTH_SHORT).show();
                }
            });

            nightActionsContainer.addView(btnViewResult);

            playersContainer.addView(nightActionsContainer);
        } catch (Exception e) {
            System.err.println("❌ ERROR in showReporterCheckOptions: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void refreshPlayerList() {
        try {
            playersContainer.removeAllViews();

            // Add role display at top
            playersContainer.addView(tvMyRole);

            // Add Reporter view result button if Reporter and in DAY phase
            if (myRole.isReporter() && gamePhase.equals("DAY") && reporterInvestigationResult != null) {
                Button btnViewReporterResult = new Button(this);
                btnViewReporterResult.setText("👁️ VIEW LAST NIGHT RESULT");
                btnViewReporterResult.setBackgroundColor(0xFF6DB3F2);
                btnViewReporterResult.setTextColor(0xFFFFFFFF);
                btnViewReporterResult.setOnClickListener(v -> {
                    String message = "Players checked: " + (reporterPlayer1 != null ? reporterPlayer1 : "?") + " and " + 
                                    (reporterPlayer2 != null ? reporterPlayer2 : "?") + "\n\n";
                    
                    if ("SAME_TEAM".equals(reporterInvestigationResult)) {
                        message += "✓ These players ARE on the same team";
                    } else {
                        message += "✗ These players are NOT on the same team";
                    }
                    
                    AlertDialog.Builder builder = new AlertDialog.Builder(GameActivity.this);
                    builder.setTitle("📋 Last Night Investigation")
                            .setMessage(message)
                            .setPositiveButton("Ok", (dialog, id) -> {
                                dialog.dismiss();
                            })
                            .show();
                });
                playersContainer.addView(btnViewReporterResult);
            }

            for (String player : realPlayers) {
                String displayName = player;
                boolean isMe = player.equals(myUsername);

                if (isMe) {
                    displayName += isHost ? " (You - Host)" : " (You)";
                }

                // Add silenced indicator
                if (ladySilencedPlayer != null && ladySilencedPlayer.equals(player)) {
                    displayName += " 🤐 [SILENCED]";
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
                        // Check if player is silenced
                        if (ladySilencedPlayer != null && ladySilencedPlayer.equals(myUsername)) {
                            showCannotVoteDialog();
                            return;
                        }

                        Toast.makeText(GameActivity.this, "You voted to eliminate " + playerName + "! 🗳️", Toast.LENGTH_SHORT).show();
                        String voteMessage = myUsername + "|" + playerName;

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
                int maxVotes = getMaxVotesNeeded();
                tvVoteCount.setText("Votes to Skip: " + voteCount + " / " + maxVotes);
            } else {
                tvVoteCount.setText("🌙 NIGHT PHASE - Waiting for actions...");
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
                btnSkip.setText("⏭️ SKIP DAY");
                btnSkip.setEnabled(true);
            } else {
                tvGamePhase.setTextColor(0xFF4169E1);
                btnSkip.setText("🌙 NIGHT");
                btnSkip.setEnabled(false);
            }
        } catch (Exception e) {
            System.err.println("❌ ERROR in updateGamePhaseDisplay: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
