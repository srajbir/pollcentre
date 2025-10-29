package com.pollcentre;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.os.Bundle;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import org.json.*;
import java.io.*;
import java.net.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class PollManagementActivity extends AppCompatActivity {

    private RecyclerView rvPolls;
    private PollAdapter adapter;
    private List<Poll> pollList = new ArrayList<>();
    private EditText etSearch;
    private Button btnSearch;
    FloatingActionButton btnAddPoll;

    private String sessionId;
    private static final String SERVER_URL = main_url.main_url + "/poll-management";
    private final SimpleDateFormat dateTimeFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_poll_management);

        sessionId = getSharedPreferences("PollCentrePrefs", MODE_PRIVATE)
                .getString("session_id", null);

        if (sessionId == null) {
            Toast.makeText(this, "Session expired, please log in again", Toast.LENGTH_LONG).show();
            finish();
            return;
        }


        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        rvPolls = findViewById(R.id.rvPolls);
        etSearch = findViewById(R.id.etSearch);
        btnAddPoll = findViewById(R.id.btnAddPoll);
        btnSearch = findViewById(R.id.btnSearch);

        adapter = new PollAdapter(this, pollList, new PollAdapter.OnPollActionListener() {
            @Override
            public void onEdit(Poll poll) {
                showPollDialog(poll, true);
            }

            @Override
            public void onDelete(Poll poll) {
                confirmDelete(poll);
            }
        });

        rvPolls.setLayoutManager(new LinearLayoutManager(this));
        rvPolls.setAdapter(adapter);

        btnSearch.setOnClickListener(v -> {
            String query = etSearch.getText().toString();
            loadPolls(query);
        });

        btnAddPoll.setOnClickListener(v -> showPollDialog(null, false));

        loadPolls(null);
    }

    // ===== Load Polls =====
    private void loadPolls(String searchQuery) {
        new Thread(() -> {
            try {
                String queryParam = (searchQuery != null && !searchQuery.trim().isEmpty())
                        ? "?search=" + URLEncoder.encode(searchQuery.trim(), "UTF-8")
                        : "";
                URL url = new URL(SERVER_URL + queryParam);

                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setRequestProperty("Cookie", "JSESSIONID=" + sessionId);

                BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) sb.append(line);

                JSONObject json = new JSONObject(sb.toString());
                if (json.getString("status").equals("success")) {
                    JSONArray polls = json.getJSONArray("polls");
                    pollList.clear();

                    for (int i = 0; i < polls.length(); i++) {
                        JSONObject p = polls.getJSONObject(i);
                        Poll poll = new Poll();
                        poll.poll_id = p.getInt("poll_id");
                        poll.title = p.getString("title");
                        poll.description = p.optString("description", "");
                        poll.status = p.getString("status");
                        poll.start_time = p.optString("start_time", "");
                        poll.end_time = p.optString("end_time", "");

                        JSONArray opts = p.getJSONArray("options");
                        for (int j = 0; j < opts.length(); j++) {
                            poll.options.add(opts.getJSONObject(j).getString("option_text"));
                        }
                        pollList.add(poll);
                    }

                    runOnUiThread(() -> adapter.notifyDataSetChanged());
                } else {
                    runOnUiThread(() ->
                            Toast.makeText(this, json.optString("message", "Failed to fetch polls"), Toast.LENGTH_SHORT).show());
                }
            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(() ->
                        Toast.makeText(this, "Failed to load polls", Toast.LENGTH_SHORT).show());
            }
        }).start();
    }


    // ===== Dialog for Create/Edit =====
    private void showPollDialog(Poll existingPoll, boolean isEdit) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(isEdit ? "Edit Poll" : "Create Poll");

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(50, 30, 50, 10);

        EditText etTitle = new EditText(this);
        etTitle.setHint("Title");

        EditText etDescription = new EditText(this);
        etDescription.setHint("Description");

        EditText etOptions = new EditText(this);
        etOptions.setHint("Enter options comma-separated");

        EditText etStart = new EditText(this);
        etStart.setFocusable(false);
        etStart.setHint("Select Start Time");

        EditText etEnd = new EditText(this);
        etEnd.setFocusable(false);
        etEnd.setHint("Select End Time");

        layout.addView(etTitle);
        layout.addView(etDescription);
        layout.addView(etOptions);
        layout.addView(etStart);
        layout.addView(etEnd);
        builder.setView(layout);

        if (isEdit && existingPoll != null) {
            etTitle.setText(existingPoll.title);
            etDescription.setText(existingPoll.description);
            etOptions.setText(String.join(", ", existingPoll.options));
            etStart.setText(existingPoll.start_time);
            etEnd.setText(existingPoll.end_time);
        }

        etStart.setOnClickListener(v -> showDateTimePicker(etStart));
        etEnd.setOnClickListener(v -> showDateTimePicker(etEnd));

        builder.setPositiveButton(isEdit ? "Update" : "Create", (d, w) -> {
            String title = etTitle.getText().toString().trim();
            String desc = etDescription.getText().toString().trim();
            String[] opts = etOptions.getText().toString().split(",");
            String start = etStart.getText().toString().trim();
            String end = etEnd.getText().toString().trim();

            List<String> options = new ArrayList<>();
            for (String o : opts) if (!o.trim().isEmpty()) options.add(o.trim());

            if (title.isEmpty() || options.size() < 2 || start.isEmpty() || end.isEmpty()) {
                Toast.makeText(this, "Fill all fields and at least 2 options", Toast.LENGTH_SHORT).show();
                return;
            }

            JSONObject req = new JSONObject();
            try {
                if (isEdit) req.put("poll_id", existingPoll.poll_id);
                req.put("title", title);
                req.put("description", desc);
                req.put("options", new JSONArray(options));
                req.put("start_time", start);
                req.put("end_time", end);
            } catch (Exception e) {}

            sendPollRequest(isEdit ? "PUT" : "POST", req);
        });

        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    // ===== Combined DateTime Picker =====
    private void showDateTimePicker(EditText targetField) {
        final Calendar calendar = Calendar.getInstance();

        DatePickerDialog datePicker = new DatePickerDialog(this,
                (view, year, month, dayOfMonth) -> {
                    calendar.set(Calendar.YEAR, year);
                    calendar.set(Calendar.MONTH, month);
                    calendar.set(Calendar.DAY_OF_MONTH, dayOfMonth);

                    TimePickerDialog timePicker = new TimePickerDialog(this,
                            (timeView, hourOfDay, minute) -> {
                                calendar.set(Calendar.HOUR_OF_DAY, hourOfDay);
                                calendar.set(Calendar.MINUTE, minute);
                                targetField.setText(dateTimeFormat.format(calendar.getTime()));
                            },
                            calendar.get(Calendar.HOUR_OF_DAY),
                            calendar.get(Calendar.MINUTE),
                            true // 24-hour format
                    );
                    timePicker.show();
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
        );
        datePicker.show();
    }

    // ===== Delete Poll =====
    private void confirmDelete(Poll poll) {
        new AlertDialog.Builder(this)
                .setTitle("Confirm Delete")
                .setMessage("Delete this poll?")
                .setPositiveButton("Yes", (d, w) -> {
                    JSONObject req = new JSONObject();
                    try {
                        req.put("poll_id", poll.poll_id);
                    } catch (Exception ignored) {}
                    sendPollRequest("DELETE", req);
                })
                .setNegativeButton("No", null)
                .show();
    }

    // ===== Send POST/PUT/DELETE =====
    private void sendPollRequest(String method, JSONObject reqJson) {
        new Thread(() -> {
            try {
                URL url = new URL(SERVER_URL);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod(method);
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setRequestProperty("Cookie", "JSESSIONID=" + sessionId);
                conn.setDoOutput(true);

                OutputStream os = conn.getOutputStream();
                os.write(reqJson.toString().getBytes());
                os.flush();

                BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) sb.append(line);

                JSONObject res = new JSONObject(sb.toString());
                runOnUiThread(() -> {
                    Toast.makeText(this, res.optString("message"), Toast.LENGTH_SHORT).show();
                    if (res.optString("status").equals("success")) loadPolls(null);
                });
            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(() -> Toast.makeText(this, "Operation failed", Toast.LENGTH_SHORT).show());
            }
        }).start();
    }
}
