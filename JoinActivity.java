package com.example.mafia;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class JoinActivity extends AppCompatActivity {

    private EditText etRoomCode;
    private Button btnJoinGame;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_join);

        etRoomCode = findViewById(R.id.et_room_code);
        btnJoinGame = findViewById(R.id.btn_join_game);

        String username = getIntent().getStringExtra("username");

        btnJoinGame.setOnClickListener(v -> {
            String code = etRoomCode.getText().toString().trim().toUpperCase();

            if (code.isEmpty() || code.length() != 6) {
                Toast.makeText(this, "Room code must be 6 characters", Toast.LENGTH_SHORT).show();
                return;
            }

            // For testing with 2 phones - ask for Host IP
            android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this);
            builder.setTitle("Enter Host IP");
            final EditText input = new EditText(this);
            input.setText("192.168.1."); // pre-fill common start
            builder.setView(input);

            builder.setPositiveButton("Connect", (dialog, which) -> {
                String hostIp = input.getText().toString().trim();
                if (!hostIp.isEmpty()) {
                    Toast.makeText(this, "Connecting to " + hostIp + ":8080...", Toast.LENGTH_LONG).show();
                    NetworkManager.getInstance().joinGame(hostIp, 8080, getIntent().getStringExtra("username"));
                }
            });

            builder.setNegativeButton("Cancel", null);
            builder.show();
        });
    }
}