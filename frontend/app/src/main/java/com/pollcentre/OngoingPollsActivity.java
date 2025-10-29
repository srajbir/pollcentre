package com.pollcentre;

import android.app.AlertDialog;
import android.os.Bundle;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;

import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;

public class OngoingPollsActivity extends AppCompatActivity {

    private EditText etSearch;
    private MaterialButton btnSearch;
    private RecyclerView recyclerOngoing;
    private OngoingAdapter adapter;
    private List<PollResult> pollList = new ArrayList<>();
    private String sessionId;

    private static final String SERVER_URL = main_url.main_url + "/ongoing";
    private static final String VOTE_URL = main_url.main_url + "/vote";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ongoing_polls);

        sessionId = getSharedPreferences("PollCentrePrefs", MODE_PRIVATE)
                .getString("session_id", null);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        recyclerOngoing = findViewById(R.id.recyclerOngoing);
        etSearch = findViewById(R.id.etSearch);
        btnSearch = findViewById(R.id.btnSearch);

        recyclerOngoing.setLayoutManager(new LinearLayoutManager(this));
        adapter = new OngoingAdapter(pollList, this::confirmVote);
        recyclerOngoing.setAdapter(adapter);

        // === Load all results initially ===
        loadOngoingPolls("");

        btnSearch.setOnClickListener(v -> {
            String query = etSearch.getText().toString().trim();
            loadOngoingPolls(query);
        });
    }

    private void loadOngoingPolls(String searchTerm) {
        new Thread(() -> {
            try {
                URL url = new URL(SERVER_URL);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();

                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setRequestProperty("Cookie", "JSESSIONID=" + sessionId);
                conn.setDoOutput(true);

                JSONObject req = new JSONObject();
                req.put("searchTerm", searchTerm);

                try (OutputStream os = conn.getOutputStream()) {
                    os.write(req.toString().getBytes());
                }

                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder res = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) res.append(line);
                reader.close();

                JSONObject json = new JSONObject(res.toString());
                if (json.getString("status").equals("success")) {
                    JSONArray polls = json.getJSONArray("polls");
                    pollList.clear();

                    for (int i = 0; i < polls.length(); i++) {
                        JSONObject p = polls.getJSONObject(i);
                        PollResult poll = new PollResult();
                        poll.pollId = p.getInt("poll_id");
                        poll.title = p.getString("title");
                        poll.description = p.getString("description");
                        poll.startTime = p.getString("start_time");
                        poll.endTime = p.getString("end_time");
                        poll.hasVoted = p.getBoolean("has_voted");

                        JSONArray optionsArr = p.getJSONArray("options");
                        for (int j = 0; j < optionsArr.length(); j++) {
                            JSONObject opt = optionsArr.getJSONObject(j);
                            OptionResult option = new OptionResult();
                            option.optionId = opt.getInt("option_id");
                            option.optionText = opt.getString("option_text");
                            poll.options.add(option);
                        }
                        pollList.add(poll);
                    }

                    runOnUiThread(() -> {
                        adapter.notifyDataSetChanged();
                        if (pollList.isEmpty()) {
                            Toast.makeText(this, "No polls found", Toast.LENGTH_SHORT).show();
                        }
                    });
                } else {
                    runOnUiThread(() -> Toast.makeText(this,
                            json.optString("message", "Error fetching polls"),
                            Toast.LENGTH_SHORT).show());
                }

            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(() ->
                        Toast.makeText(this, "Server error: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private void confirmVote(int pollId, int optionId) {
        new AlertDialog.Builder(this)
                .setTitle("Confirm Vote")
                .setMessage("Are you sure you want to cast this vote?")
                .setPositiveButton("Yes", (d, w) -> castVote(pollId, optionId))
                .setNegativeButton("No", null)
                .show();
    }

    private void castVote(int pollId, int optionId) {
        new Thread(() -> {
            try {
                URL url = new URL(VOTE_URL);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setRequestProperty("Cookie", "JSESSIONID=" + sessionId);
                conn.setDoOutput(true);

                JSONObject req = new JSONObject();
                req.put("poll_id", pollId);
                req.put("option_id", optionId);

                try (OutputStream os = conn.getOutputStream()) {
                    os.write(req.toString().getBytes());
                }

                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder res = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) res.append(line);
                reader.close();

                JSONObject json = new JSONObject(res.toString());
                String msg = json.getString("message");
                runOnUiThread(() -> Toast.makeText(this, msg, Toast.LENGTH_SHORT).show());

                if (json.getString("status").equals("success"))
                    runOnUiThread(() -> loadOngoingPolls(""));

            } catch (Exception e) {
                runOnUiThread(() ->
                        Toast.makeText(this, "Vote failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }
}
