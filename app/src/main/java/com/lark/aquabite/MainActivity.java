package com.lark.aquabite;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.TimePicker;
import androidx.cardview.widget.CardView;
import androidx.appcompat.app.AppCompatActivity;

import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;
import com.github.mikephil.charting.interfaces.datasets.ILineDataSet;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.ListenerRegistration;

public class MainActivity extends AppCompatActivity {

    private LineChart lineChart;
    private TextView phValueTextView, temperatureValueTextView, turbidityValueTextView;
    private TextView feederTimer1TextView, feederTimer2TextView;
    private CardView feederTimer1Card, feederTimer2Card;
    private FirebaseFirestore db;
    private FirebaseDatabase rtdb;
    private ListenerRegistration phListener, temperatureListener, turbidityListener;
    private DatabaseReference alarm1Ref, alarm2Ref;
    private boolean phAlertShown = false, tempAlertShown = false, turbidityAlertShown = false;


    private void updateChart(LineChart chart, String label, double value) {
        LineData data = chart.getData();
        if (data == null) {
            data = new LineData();
            chart.setData(data);
        }

        ILineDataSet set = data.getDataSetByLabel(label, true);
        if (set == null) {
            LineDataSet newSet = new LineDataSet(null, label);
            newSet.setLineWidth(2f);
            newSet.setCircleRadius(4f);
            newSet.setDrawValues(false);
            newSet.setDrawCircles(true);
            newSet.setMode(LineDataSet.Mode.LINEAR);
            data.addDataSet(newSet);
        }

        set = data.getDataSetByLabel(label, true);

        data.addEntry(new Entry(set.getEntryCount(), (float) value), data.getIndexOfDataSet(set));
        data.notifyDataChanged();
        chart.notifyDataSetChanged();
        chart.setVisibleXRangeMaximum(20); // show last 20 values
        chart.moveViewToX(data.getEntryCount());
    }



    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);



        // ✅ Use the class variable, not a new local one
        lineChart = findViewById(R.id.lineChart);
        lineChart.getDescription().setEnabled(false);
        lineChart.setTouchEnabled(true);
        lineChart.setDragEnabled(true);
        lineChart.setScaleEnabled(true);
        lineChart.setPinchZoom(true);

        // Initialize TextViews
        phValueTextView = findViewById(R.id.phValue);
        temperatureValueTextView = findViewById(R.id.temperatureValue);
        turbidityValueTextView = findViewById(R.id.turbidityValue);
        feederTimer1TextView = findViewById(R.id.feederTimer1Value);
        feederTimer2TextView = findViewById(R.id.feederTimer2Value);

        // Initialize CardViews
        feederTimer1Card = findViewById(R.id.feederTimer1Card);
        feederTimer2Card = findViewById(R.id.feederTimer2Card);

        // Initialize Firestore and Realtime Database
        db = FirebaseFirestore.getInstance();
        rtdb = FirebaseDatabase.getInstance("https://aquabite-1e456-default-rtdb.asia-southeast1.firebasedatabase.app/");

        // Set up real-time listeners
        setupRealtimeListeners();

        // Set up click listeners for timer cards
        setupCardClickListeners();

        Button btnNext = findViewById(R.id.btnGraph);
        btnNext.setOnClickListener(v -> {
            Intent intent = new Intent(MainActivity.this, GraphActivity.class);

            // Pass latest readings
            intent.putExtra("phValue", phValueTextView.getText().toString());
            intent.putExtra("temperatureValue", temperatureValueTextView.getText().toString());
            intent.putExtra("turbidityValue", turbidityValueTextView.getText().toString());

            startActivity(intent);
        });

    }


    private void setupRealtimeListeners() {
        // Listener for PH collection (Firestore)
        phListener = db.collection("PH")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(1)
                .addSnapshotListener((snapshots, e) -> {
                    if (e != null) {
                        phValueTextView.setText("Error");
                        return;
                    }
                    if (snapshots != null && !snapshots.isEmpty()) {
                        Double phValue = snapshots.getDocuments().get(0).getDouble("PH");
                        if (phValue != null) {
                            phValueTextView.setText(String.format("%.2f", phValue));
                            updateChart(lineChart, "pH", phValue);
                            // Check pH threshold
                            if ((phValue < 5 || phValue > 10) && !phAlertShown) {
                                showAlertDialog("pH Alert", "pH level is out of safe range: " + String.format("%.2f", phValue));
                                phAlertShown = true;
                            } else if (phValue >= 5 && phValue <= 10 && phAlertShown) {
                                phAlertShown = false; // Reset alert when value returns to normal
                            }
                        } else {
                            phValueTextView.setText("N/A");
                        }
                    } else {
                        phValueTextView.setText("N/A");
                    }
                });

        // Listener for TEMPERATURE collection (Firestore)
        temperatureListener = db.collection("TEMPERATURE")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(1)
                .addSnapshotListener((snapshots, e) -> {
                    if (e != null) {
                        temperatureValueTextView.setText("Error");
                        return;
                    }
                    if (snapshots != null && !snapshots.isEmpty()) {
                        Double tempValue = snapshots.getDocuments().get(0).getDouble("Temperature");
                        if (tempValue != null) {
                            temperatureValueTextView.setText(String.format("%.2f°C", tempValue));
                            updateChart(lineChart, "Temperature", tempValue);
                            // Check Temperature threshold
                            if (tempValue > 33 && !tempAlertShown) {
                                showAlertDialog("Temperature Alert", "Temperature is too high: " + String.format("%.2f°C", tempValue));
                                tempAlertShown = true;
                            } else if (tempValue <= 33 && tempAlertShown) {
                                tempAlertShown = false; // Reset alert when value returns to normal
                            }
                        } else {
                            temperatureValueTextView.setText("N/A");
                        }
                    } else {
                        temperatureValueTextView.setText("N/A");
                    }
                });

        // Listener for TURBIDITY collection (Firestore)
        turbidityListener = db.collection("TURBIDITY")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(1)
                .addSnapshotListener((snapshots, e) -> {
                    if (e != null) {
                        turbidityValueTextView.setText("Error");
                        return;
                    }
                    if (snapshots != null && !snapshots.isEmpty()) {
                        Double turbidValue = snapshots.getDocuments().get(0).getDouble("Turbidity");
                        if (turbidValue != null) {
                            turbidityValueTextView.setText(String.format("%.2f NTU", turbidValue));
                            updateChart(lineChart, "Turbidity", turbidValue);

                            // Check Turbidity threshold
                            if (turbidValue >= 50 && !turbidityAlertShown) {
                                showAlertDialog("Turbidity Alert", "Turbidity is too high: " + String.format("%.2f NTU", turbidValue));
                                turbidityAlertShown = true;
                            } else if (turbidValue < 50 && turbidityAlertShown) {
                                turbidityAlertShown = false; // Reset alert when value returns to normal
                            }
                        } else {
                            turbidityValueTextView.setText("N/A");
                        }
                    } else {
                        turbidityValueTextView.setText("N/A");
                    }
                });

        // Listener for alarm1 (Realtime Database)
        alarm1Ref = rtdb.getReference("alarm1");
        alarm1Ref.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                String alarm1Value = snapshot.getValue(String.class);
                if (alarm1Value != null) {
                    feederTimer1TextView.setText(alarm1Value);
                } else {
                    feederTimer1TextView.setText("N/A");
                }
            }

            @Override
            public void onCancelled(DatabaseError error) {
                feederTimer1TextView.setText("Error");
            }
        });

        // Listener for alarm2 (Realtime Database)
        alarm2Ref = rtdb.getReference("alarm2");
        alarm2Ref.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                String alarm2Value = snapshot.getValue(String.class);
                if (alarm2Value != null) {
                    feederTimer2TextView.setText(alarm2Value);
                } else {
                    feederTimer2TextView.setText("N/A");
                }
            }

            @Override
            public void onCancelled(DatabaseError error) {
                feederTimer2TextView.setText("Error");
            }
        });
    }

    private void setupCardClickListeners() {
        // Click listener for Feeder Timer 1 Card
        feederTimer1Card.setOnClickListener(v -> showTimePickerDialog("alarm1", feederTimer1TextView));

        // Click listener for Feeder Timer 2 Card
        feederTimer2Card.setOnClickListener(v -> showTimePickerDialog("alarm2", feederTimer2TextView));
    }

    private void showTimePickerDialog(String alarmPath, TextView textView) {
        // Create a TimePicker dialog
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Set " + (alarmPath.equals("alarm1") ? "Feeder Timer 1" : "Feeder Timer 2"));

        // Inflate TimePicker
        TimePicker timePicker = new TimePicker(this);
        timePicker.setIs24HourView(false); // Use 12-hour format with AM/PM
        builder.setView(timePicker);

        // Set positive button (Save)
        builder.setPositiveButton("Save", (dialog, which) -> {
            int hour = timePicker.getHour();
            int minute = timePicker.getMinute();
            String period = hour >= 12 ? "PM" : "AM";
            if (hour == 0) hour = 12;
            else if (hour > 12) hour -= 12;
            String timeString = String.format("%02d:%02d %s", hour, minute, period);

            // Update Realtime Database
            rtdb.getReference(alarmPath).setValue(timeString, (error, ref) -> {
                if (error != null) {
                    textView.setText("Error");
                } else {
                    textView.setText(timeString);
                }
            });
        });

        // Set negative button (Cancel)
        builder.setNegativeButton("Cancel", null);

        // Show dialog
        builder.create().show();
    }

    private void showAlertDialog(String title, String message) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(title)
                .setMessage(message)
                .setPositiveButton("OK", null)
                .setCancelable(true)
                .create()
                .show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // Remove Firestore listeners to prevent memory leaks
        if (phListener != null) phListener.remove();
        if (temperatureListener != null) temperatureListener.remove();
        if (turbidityListener != null) turbidityListener.remove();
        // Note: Realtime Database listeners are automatically removed when activity is destroyed
    }


}