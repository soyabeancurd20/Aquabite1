package com.lark.aquabite;

import android.app.AlertDialog;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.TimePicker;
import androidx.cardview.widget.CardView;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.ListenerRegistration;

public class SensorActivity extends AppCompatActivity {

    private TextView phValueTextView, temperatureValueTextView, turbidityValueTextView;
    private TextView feederTimer1TextView, feederTimer2TextView;
    private CardView feederTimer1Card, feederTimer2Card;
    private FirebaseFirestore db;
    private FirebaseDatabase rtdb;
    private ListenerRegistration phListener, temperatureListener, turbidityListener;
    private DatabaseReference alarm1Ref, alarm2Ref;
    private boolean phAlertShown = false, tempAlertShown = false, turbidityAlertShown = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sensor);

        phValueTextView = findViewById(R.id.phValue);
        temperatureValueTextView = findViewById(R.id.temperatureValue);
        turbidityValueTextView = findViewById(R.id.turbidityValue);
        feederTimer1TextView = findViewById(R.id.feederTimer1Value);
        feederTimer2TextView = findViewById(R.id.feederTimer2Value);

        feederTimer1Card = findViewById(R.id.feederTimer1Card);
        feederTimer2Card = findViewById(R.id.feederTimer2Card);

        db = FirebaseFirestore.getInstance();
        rtdb = FirebaseDatabase.getInstance("https://aquabite-1e456-default-rtdb.asia-southeast1.firebasedatabase.app/");

        setupRealtimeListeners();
        setupCardClickListeners();
    }

    private void setupRealtimeListeners() {
        // same Firestore + RTDB listeners you already had in MainActivity
        // (phListener, temperatureListener, turbidityListener, alarm1Ref, alarm2Ref)
    }

    private void setupCardClickListeners() {
        feederTimer1Card.setOnClickListener(v -> showTimePickerDialog("alarm1", feederTimer1TextView));
        feederTimer2Card.setOnClickListener(v -> showTimePickerDialog("alarm2", feederTimer2TextView));
    }

    private void showTimePickerDialog(String alarmPath, TextView textView) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Set " + (alarmPath.equals("alarm1") ? "Feeder Timer 1" : "Feeder Timer 2"));

        TimePicker timePicker = new TimePicker(this);
        timePicker.setIs24HourView(false);
        builder.setView(timePicker);

        builder.setPositiveButton("Save", (dialog, which) -> {
            int hour = timePicker.getHour();
            int minute = timePicker.getMinute();
            String period = hour >= 12 ? "PM" : "AM";
            if (hour == 0) hour = 12;
            else if (hour > 12) hour -= 12;
            String timeString = String.format("%02d:%02d %s", hour, minute, period);

            rtdb.getReference(alarmPath).setValue(timeString, (error, ref) -> {
                if (error != null) {
                    textView.setText("Error");
                } else {
                    textView.setText(timeString);
                }
            });
        });

        builder.setNegativeButton("Cancel", null);
        builder.create().show();
    }

    private void showAlertDialog(String title, String message) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("OK", null)
                .setCancelable(true)
                .create()
                .show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (phListener != null) phListener.remove();
        if (temperatureListener != null) temperatureListener.remove();
        if (turbidityListener != null) turbidityListener.remove();
    }
}
