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

            if (code.isEmpty()) {
                Toast.makeText(this, "Please enter room code", Toast.LENGTH_SHORT).show();
                return;
            }

            if (code.length() != 6) {
                Toast.makeText(this, "Room code must be 6 characters", Toast.LENGTH_SHORT).show();
                return;
            }

            Toast.makeText(this, "Trying to join room: " + code, Toast.LENGTH_SHORT).show();

            // For now we simulate connection (real connection coming soon)
            // In real version we would convert code to IP, but for testing we use a fixed test
            NetworkManager.getInstance().joinGame("192.168.1.100", 8080, username);   // placeholder IP

            Toast.makeText(this, "Connection attempt started...\n(Check Logcat for messages)", Toast.LENGTH_LONG).show();
        });
    }
}