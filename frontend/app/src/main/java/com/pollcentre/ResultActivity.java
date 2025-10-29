package com.pollcentre;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

import java.util.ArrayList;
import java.util.List;

public class ResultActivity extends AppCompatActivity {

    private EditText etSearch;
    private MaterialButton btnSearch;
    private RecyclerView recyclerResults;
    private ResultAdapter adapter;
    private List<PollResult> pollList = new ArrayList<>();

    private MaterialToolbar toolbar;
    private String sessionId;

    private static final String SERVER_URL = main_url.main_url + "/result";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_result);

        sessionId = getSharedPreferences("PollCentrePrefs", MODE_PRIVATE)
                .getString("session_id", null);

        // === Toolbar ===
        toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        // === Initialize views ===
        etSearch = findViewById(R.id.etSearch);
        btnSearch = findViewById(R.id.btnSearch);
        recyclerResults = findViewById(R.id.recyclerResults);

        recyclerResults.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ResultAdapter(pollList);
        recyclerResults.setAdapter(adapter);

        // === Load all results initially ===
        fetchResults("");

        btnSearch.setOnClickListener(v -> {
            String query = etSearch.getText().toString().trim();
            fetchResults(query);
        });
    }

    private void fetchResults(String searchTerm) {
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
                StringBuilder response = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) response.append(line);
                reader.close();

                JSONObject jsonRes = new JSONObject(response.toString());

                if (jsonRes.getString("status").equals("success")) {
                    JSONArray polls = jsonRes.getJSONArray("polls");
                    pollList.clear();

                    for (int i = 0; i < polls.length(); i++) {
                        JSONObject p = polls.getJSONObject(i);

                        PollResult poll = new PollResult();
                        poll.pollId = p.getInt("poll_id");
                        poll.title = p.getString("title");
                        poll.description = p.optString("description", "");
                        poll.status = p.getString("status");
                        poll.startTime = p.optString("start_time", "");
                        poll.endTime = p.optString("end_time", "");

                        JSONArray optionsArr = p.getJSONArray("options");
                        int totalVotes = 0;
                        for (int j = 0; j < optionsArr.length(); j++) {
                            totalVotes += optionsArr.getJSONObject(j).getInt("total_votes");
                        }

                        for (int j = 0; j < optionsArr.length(); j++) {
                            JSONObject opt = optionsArr.getJSONObject(j);
                            OptionResult option = new OptionResult();
                            option.optionText = opt.getString("option_text");
                            option.totalVotes = opt.getInt("total_votes");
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
                            jsonRes.optString("message", "Error fetching results"),
                            Toast.LENGTH_SHORT).show());
                }

            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(() ->
                        Toast.makeText(this, "Server error: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }
}
