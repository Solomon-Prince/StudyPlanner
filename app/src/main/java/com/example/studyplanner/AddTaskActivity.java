package com.example.studyplanner;

import android.Manifest;
import android.app.AlarmManager;
import android.app.DatePickerDialog;
import android.app.PendingIntent;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Calendar;
import java.util.HashMap;
import java.util.Map;

public class AddTaskActivity extends AppCompatActivity {

    EditText etTitle, etDesc, etDate, etTime;
    Button btnSave;

    FirebaseFirestore db;
    FirebaseAuth auth;

    String taskId = null;
    Calendar reminderCalendar = Calendar.getInstance();

    int selectedYear = -1;
    int selectedMonth = -1;
    int selectedDay = -1;
    int selectedHour = -1;
    int selectedMinute = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_task);

        etTitle = findViewById(R.id.etTaskTitle);
        etDesc = findViewById(R.id.etTaskDesc);
        etDate = findViewById(R.id.etTaskDate);
        etTime = findViewById(R.id.etTaskTime);
        btnSave = findViewById(R.id.btnSaveTask);

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        askNotificationPermission();

        taskId = getIntent().getStringExtra("taskId");

        if (taskId != null) {
            etTitle.setText(getIntent().getStringExtra("title"));
            etDesc.setText(getIntent().getStringExtra("description"));
            btnSave.setText("Update Task");
        }

        etDate.setOnClickListener(v -> showDatePicker());
        etTime.setOnClickListener(v -> showTimePicker());

        btnSave.setOnClickListener(v -> saveTask());
    }

    private void showDatePicker() {
        Calendar now = Calendar.getInstance();

        DatePickerDialog datePickerDialog = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    selectedYear = year;
                    selectedMonth = month;
                    selectedDay = dayOfMonth;

                    etDate.setText(year + "-" + (month + 1) + "-" + dayOfMonth);
                },
                now.get(Calendar.YEAR),
                now.get(Calendar.MONTH),
                now.get(Calendar.DAY_OF_MONTH)
        );

        datePickerDialog.show();
    }

    private void showTimePicker() {
        Calendar now = Calendar.getInstance();

        TimePickerDialog timePickerDialog = new TimePickerDialog(
                this,
                (view, hourOfDay, minute) -> {
                    selectedHour = hourOfDay;
                    selectedMinute = minute;

                    String timeText = String.format("%02d:%02d", hourOfDay, minute);
                    etTime.setText(timeText);
                },
                now.get(Calendar.HOUR_OF_DAY),
                now.get(Calendar.MINUTE),
                false
        );

        timePickerDialog.show();
    }

    private void saveTask() {
        String title = etTitle.getText().toString().trim();
        String desc = etDesc.getText().toString().trim();
        String date = etDate.getText().toString().trim();
        String time = etTime.getText().toString().trim();

        if (TextUtils.isEmpty(title)) {
            etTitle.setError("Enter task title");
            return;
        }

        if (TextUtils.isEmpty(date)) {
            etDate.setError("Select date");
            return;
        }

        if (TextUtils.isEmpty(time)) {
            etTime.setError("Select time");
            return;
        }

        if (auth.getCurrentUser() == null) {
            Toast.makeText(this, "Please login again", Toast.LENGTH_SHORT).show();
            return;
        }

        reminderCalendar.set(Calendar.YEAR, selectedYear);
        reminderCalendar.set(Calendar.MONTH, selectedMonth);
        reminderCalendar.set(Calendar.DAY_OF_MONTH, selectedDay);
        reminderCalendar.set(Calendar.HOUR_OF_DAY, selectedHour);
        reminderCalendar.set(Calendar.MINUTE, selectedMinute);
        reminderCalendar.set(Calendar.SECOND, 0);

        if (reminderCalendar.getTimeInMillis() <= System.currentTimeMillis()) {
            Toast.makeText(this, "Choose a future time", Toast.LENGTH_SHORT).show();
            return;
        }

        String uid = auth.getCurrentUser().getUid();

        Map<String, Object> task = new HashMap<>();
        task.put("title", title);
        task.put("description", desc);
        task.put("date", date);
        task.put("time", time);
        task.put("reminderTime", reminderCalendar.getTimeInMillis());
        task.put("uid", uid);

        if (taskId == null) {
            db.collection("tasks")
                    .add(task)
                    .addOnSuccessListener(documentReference -> {
                        scheduleReminder(title, reminderCalendar.getTimeInMillis());
                        Toast.makeText(this, "Task Saved and Reminder Set", Toast.LENGTH_SHORT).show();
                        finish();
                    })
                    .addOnFailureListener(e -> {
                        Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    });
        } else {
            db.collection("tasks").document(taskId)
                    .update(task)
                    .addOnSuccessListener(aVoid -> {
                        scheduleReminder(title, reminderCalendar.getTimeInMillis());
                        Toast.makeText(this, "Task Updated and Reminder Set", Toast.LENGTH_SHORT).show();
                        finish();
                    })
                    .addOnFailureListener(e -> {
                        Toast.makeText(this, "Update failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    });
        }
    }

    private void scheduleReminder(String title, long reminderTime) {
        Intent intent = new Intent(this, ReminderReceiver.class);
        intent.putExtra("title", title);

        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                this,
                (int) System.currentTimeMillis(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        AlarmManager alarmManager = (AlarmManager) getSystemService(ALARM_SERVICE);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    reminderTime,
                    pendingIntent
            );
        } else {
            alarmManager.setExact(
                    AlarmManager.RTC_WAKEUP,
                    reminderTime,
                    pendingIntent
            );
        }
    }

    private void askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(
                        this,
                        new String[]{Manifest.permission.POST_NOTIFICATIONS},
                        100
                );
            }
        }
    }
}