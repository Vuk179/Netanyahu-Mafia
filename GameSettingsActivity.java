package com.example.mafia;

import android.os.Bundle;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class GameSettingsActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_game_settings);

        EditText etMafiaCount = findViewById(R.id.et_mafia_count);
        CheckBox cbDoctor = findViewById(R.id.cb_doctor);
        CheckBox cbDetective = findViewById(R.id.cb_detective);
        Button btnSave = findViewById(R.id.btn_save_settings);

        btnSave.setOnClickListener(v -> {
            int mafiaCount = Integer.parseInt(etMafiaCount.getText().toString());
            boolean useDoctor = cbDoctor.isChecked();
            boolean useDetective = cbDetective.isChecked();

            Toast.makeText(this, "Settings saved:\nMafia: " + mafiaCount
                    + "\nDoctor: " + useDoctor
                    + "\nDetective: " + useDetective, Toast.LENGTH_LONG).show();

            finish(); // go back to host lobby
        });
    }
}