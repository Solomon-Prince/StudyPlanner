package com.example.studyplanner;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ListView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;

public class MainActivity extends AppCompatActivity {

    Button btnAddTask, btnLogout;
    ListView listTasks;

    FirebaseAuth auth;
    FirebaseFirestore db;

    ArrayList<String> taskList;
    ArrayList<String> taskIds;
    ArrayList<String> taskTitles;
    ArrayList<String> taskDescs;

    ArrayAdapter<String> adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        btnAddTask = findViewById(R.id.btnAddTask);
        btnLogout = findViewById(R.id.btnLogout);
        listTasks = findViewById(R.id.listTasks);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        taskList = new ArrayList<>();
        taskIds = new ArrayList<>();
        taskTitles = new ArrayList<>();
        taskDescs = new ArrayList<>();

        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, taskList);
        listTasks.setAdapter(adapter);

        // Add Task
        btnAddTask.setOnClickListener(v -> {
            startActivity(new Intent(MainActivity.this, AddTaskActivity.class));
        });

        // Logout
        btnLogout.setOnClickListener(v -> {
            auth.signOut();
            startActivity(new Intent(MainActivity.this, LoginActivity.class));
            finish();
        });

        // EDIT (click)
        listTasks.setOnItemClickListener((parent, view, position, id) -> {
            Intent intent = new Intent(MainActivity.this, AddTaskActivity.class);
            intent.putExtra("taskId", taskIds.get(position));
            intent.putExtra("title", taskTitles.get(position));
            intent.putExtra("description", taskDescs.get(position));
            startActivity(intent);
        });

        // DELETE (long press)
        listTasks.setOnItemLongClickListener((parent, view, position, id) -> {
            String taskId = taskIds.get(position);

            db.collection("tasks").document(taskId)
                    .delete()
                    .addOnSuccessListener(aVoid -> {
                        Toast.makeText(this, "Task Deleted", Toast.LENGTH_SHORT).show();
                        loadTasks();
                    })
                    .addOnFailureListener(e -> {
                        Toast.makeText(this, "Delete failed", Toast.LENGTH_SHORT).show();
                    });

            return true;
        });

        loadTasks();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadTasks();
    }

    private void loadTasks() {
        if (auth.getCurrentUser() == null) {
            Toast.makeText(this, "Please login again", Toast.LENGTH_SHORT).show();
            return;
        }

        String uid = auth.getCurrentUser().getUid();

        db.collection("tasks")
                .whereEqualTo("uid", uid)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {

                    taskList.clear();
                    taskIds.clear();
                    taskTitles.clear();
                    taskDescs.clear();

                    for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                        String title = doc.getString("title");
                        String desc = doc.getString("description");

                        if (title == null) title = "";
                        if (desc == null) desc = "";

                        taskList.add(title + "\n" + desc);
                        taskIds.add(doc.getId());
                        taskTitles.add(title);
                        taskDescs.add(desc);
                    }

                    adapter.notifyDataSetChanged();
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }
}