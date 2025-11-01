package com.lark.aquabite;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;


import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.os.Bundle;
import android.os.Environment;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;
import com.github.mikephil.charting.interfaces.datasets.ILineDataSet;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class GraphActivity extends AppCompatActivity {

    private DatabaseReference dbRef;
    private List<String> phList = new ArrayList<>();
    private List<String> tempList = new ArrayList<>();
    private List<String> turbList = new ArrayList<>();

    private LineChart lineChart;
    private FirebaseFirestore db;
    private ListenerRegistration phListener, temperatureListener, turbidityListener;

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
        chart.setVisibleXRangeMaximum(20);
        chart.moveViewToX(data.getEntryCount());
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_graph);

        lineChart = findViewById(R.id.lineChart);
        lineChart.getDescription().setEnabled(false);
        lineChart.setTouchEnabled(true);
        lineChart.setDragEnabled(true);
        lineChart.setScaleEnabled(true);
        lineChart.setPinchZoom(true);

        db = FirebaseFirestore.getInstance();

        // Show last readings
        String phValue = getIntent().getStringExtra("phValue");
        String tempValue = getIntent().getStringExtra("temperatureValue");
        String turbValue = getIntent().getStringExtra("turbidityValue");

        if (phValue != null) {
            try { updateChart(lineChart, "pH", Double.parseDouble(phValue)); } catch (NumberFormatException ignored) {}
        }
        if (tempValue != null) {
            try { updateChart(lineChart, "Temperature", Double.parseDouble(tempValue)); } catch (NumberFormatException ignored) {}
        }
        if (turbValue != null) {
            try { updateChart(lineChart, "Turbidity", Double.parseDouble(turbValue)); } catch (NumberFormatException ignored) {}
        }

        setupRealtimeChartUpdates();

        MaterialButton btnNext = findViewById(R.id.btnNext);
        btnNext.setOnClickListener(v -> startActivity(new Intent(GraphActivity.this, SensorActivity.class)));

        // 🔹 New: PDF Download button
        MaterialButton btnDownloadPdf = findViewById(R.id.btnDownloadPdf);
        btnDownloadPdf.setOnClickListener(v -> downloadAllDataToPDF());
    }

    private void setupRealtimeChartUpdates() {
        phListener = db.collection("PH")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(1)
                .addSnapshotListener((snapshots, e) -> {
                    if (e != null || snapshots == null || snapshots.isEmpty()) return;
                    Double ph = snapshots.getDocuments().get(0).getDouble("PH");
                    if (ph != null) updateChart(lineChart, "pH", ph);
                });

        temperatureListener = db.collection("TEMPERATURE")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(1)
                .addSnapshotListener((snapshots, e) -> {
                    if (e != null || snapshots == null || snapshots.isEmpty()) return;
                    Double temp = snapshots.getDocuments().get(0).getDouble("Temperature");
                    if (temp != null) updateChart(lineChart, "Temperature", temp);
                });

        turbidityListener = db.collection("TURBIDITY")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(1)
                .addSnapshotListener((snapshots, e) -> {
                    if (e != null || snapshots == null || snapshots.isEmpty()) return;
                    Double turb = snapshots.getDocuments().get(0).getDouble("Turbidity");
                    if (turb != null) updateChart(lineChart, "Turbidity", turb);
                });
    }

    // 🔹 DOWNLOAD ALL FIRESTORE DATA AND CREATE A PDF REPORT
    private void downloadAllDataToPDF() {
        StringBuilder reportBuilder = new StringBuilder();
        reportBuilder.append("AquaBite Sensor Report\n\n");

        db.collection("PH").get().addOnSuccessListener(phSnap -> {
            reportBuilder.append("=== pH Readings ===\n");
            for (QueryDocumentSnapshot doc : phSnap) {
                Double ph = doc.getDouble("PH");
                String ts = String.valueOf(doc.getTimestamp("timestamp"));
                reportBuilder.append(String.format(Locale.US, "pH: %.2f | %s\n", ph, ts));
            }

            db.collection("TEMPERATURE").get().addOnSuccessListener(tempSnap -> {
                reportBuilder.append("\n=== Temperature Readings ===\n");
                for (QueryDocumentSnapshot doc : tempSnap) {
                    Double temp = doc.getDouble("Temperature");
                    String ts = String.valueOf(doc.getTimestamp("timestamp"));
                    reportBuilder.append(String.format(Locale.US, "Temp: %.2f°C | %s\n", temp, ts));
                }

                db.collection("TURBIDITY").get().addOnSuccessListener(turbSnap -> {
                    reportBuilder.append("\n=== Turbidity Readings ===\n");
                    for (QueryDocumentSnapshot doc : turbSnap) {
                        Double turb = doc.getDouble("Turbidity");
                        String ts = String.valueOf(doc.getTimestamp("timestamp"));
                        reportBuilder.append(String.format(Locale.US, "Turbidity: %.2f NTU | %s\n", turb, ts));
                    }

                    // Create the PDF
                    createPdfReport(reportBuilder.toString());
                });
            });
        });
    }

    private void createPdfReport(String text) {
        PdfDocument pdfDocument = new PdfDocument();
        Paint paint = new Paint();
        paint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL));
        paint.setTextSize(12);

        PdfDocument.PageInfo pageInfo = new PdfDocument.PageInfo.Builder(595, 842, 1).create(); // A4
        PdfDocument.Page page = pdfDocument.startPage(pageInfo);
        Canvas canvas = page.getCanvas();

        int x = 40, y = 60;
        for (String line : text.split("\n")) {
            canvas.drawText(line, x, y, paint);
            y += 20;
            if (y > 780) { // new page if too long
                pdfDocument.finishPage(page);
                pageInfo = new PdfDocument.PageInfo.Builder(595, 842, pdfDocument.getPages().size() + 1).create();
                page = pdfDocument.startPage(pageInfo);
                canvas = page.getCanvas();
                y = 60;
            }
        }

        pdfDocument.finishPage(page);

        try {
            File path = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
            File file = new File(path, "AquaBite_SensorReport.pdf");
            FileOutputStream fos = new FileOutputStream(file);
            pdfDocument.writeTo(fos);
            pdfDocument.close();
            fos.close();

            Toast.makeText(this, "PDF saved to: " + file.getAbsolutePath(), Toast.LENGTH_LONG).show();
        } catch (IOException e) {
            Toast.makeText(this, "Error saving PDF: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (phListener != null) phListener.remove();
        if (temperatureListener != null) temperatureListener.remove();
        if (turbidityListener != null) turbidityListener.remove();
    }
}
