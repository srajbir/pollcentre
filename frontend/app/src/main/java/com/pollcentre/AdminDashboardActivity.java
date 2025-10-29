package com.pollcentre;

import androidx.activity.OnBackPressedCallback;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.Toast;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.card.MaterialCardView;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

public class AdminDashboardActivity extends AppCompatActivity {

    MaterialCardView cardProfile, cardUsers, cardPolls, cardResults, cardVote;

    MaterialToolbar toolbar;

    private String sessionId;

    private static final String LOGOUT_URL = main_url.main_url + "/logout";

    private static final String PREF_NAME = "PollCentrePrefs";
    private static final String SESSION_KEY = "session_id";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_dashboard);

        cardProfile = findViewById(R.id.cardProfile);
        cardUsers = findViewById(R.id.cardUsers);
        cardPolls = findViewById(R.id.cardPolls);
        cardResults = findViewById(R.id.cardResults);
        toolbar = findViewById(R.id.toolbar);
        cardVote = findViewById(R.id.cardVote);
        setSupportActionBar(toolbar);

        toolbar.setNavigationOnClickListener(v -> {
            // You can either go back or show your logout confirmation
            new AlertDialog.Builder(AdminDashboardActivity.this)
                    .setTitle("Logout")
                    .setMessage("Are you sure you want to logout?")
                    .setPositiveButton("Yes", (dialog, which) -> performLogout())
                    .setNegativeButton("No", (dialog, which) -> dialog.dismiss())
                    .show();
        });

        OnBackPressedCallback callback = new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                new AlertDialog.Builder(AdminDashboardActivity.this)
                        .setTitle("Logout")
                        .setMessage("Are you sure you want to logout?")
                        .setPositiveButton("Yes", (dialog, which) -> performLogout())
                        .setNegativeButton("No", (dialog, which) -> dialog.dismiss())
                        .show();
            }
        };
        getOnBackPressedDispatcher().addCallback(this, callback);

        // Retrieve stored session
        sessionId = getSharedPreferences("PollCentrePrefs", MODE_PRIVATE).getString("session_id", null);

        // ✅ Check if session is missing or expired
        if (sessionId == null) {
            Toast.makeText(this, "Session expired. Please log in again.", Toast.LENGTH_SHORT).show();
            Intent intent = new Intent(this, MainActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return;
        }

        // === Profile Click ===
        cardProfile.setOnClickListener(v -> {
            Intent intent = new Intent(AdminDashboardActivity.this, ProfileActivity.class);
            startActivity(intent);
        });

        // === Users Management - cardUsers ===
        cardUsers.setOnClickListener(view -> {
            Intent intent = new Intent(AdminDashboardActivity.this, UserManagementActivity.class);
            startActivity(intent);
        });

        // === Ongoing Polls Click ===
        cardPolls.setOnClickListener(v -> {
            Intent intent = new Intent(AdminDashboardActivity.this, PollManagementActivity.class);
            startActivity(intent);
        });

        cardVote.setOnClickListener(v -> {
            Intent intent = new Intent(AdminDashboardActivity.this, OngoingPollsActivity.class);
            startActivity(intent);
        });
        // === Poll Results Click ===
        cardResults.setOnClickListener(v -> {
            Intent intent = new Intent(AdminDashboardActivity.this, ResultActivity.class);
            startActivity(intent);
        });
    }

    private void performLogout() {
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                URL url = new URL(LOGOUT_URL);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");

                // ✅ Send the session cookie
                if (sessionId != null && !sessionId.isEmpty()) {
                    conn.setRequestProperty("Cookie", "JSESSIONID=" + sessionId);
                }

                conn.setDoInput(true);
                conn.setDoOutput(false);

                int responseCode = conn.getResponseCode();
                if (responseCode == HttpURLConnection.HTTP_OK) {
                    // ✅ Clear session ID from SharedPreferences
                    getSharedPreferences(PREF_NAME, MODE_PRIVATE)
                            .edit()
                            .remove(SESSION_KEY)
                            .apply();

                    runOnUiThread(() -> {
                        Toast.makeText(AdminDashboardActivity.this, "Logged out successfully", Toast.LENGTH_SHORT).show();

                        // ✅ Navigate safely to MainActivity
                        Intent intent = new Intent(AdminDashboardActivity.this, MainActivity.class);
                        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(intent);
                        finish();
                    });
                } else {
                    // ✅ Handle server error response gracefully
                    BufferedReader reader = new BufferedReader(
                            new InputStreamReader(conn.getErrorStream() != null ? conn.getErrorStream() : conn.getInputStream())
                    );
                    StringBuilder response = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        response.append(line);
                    }
                    reader.close();

                    try {
                        final String errorMessage = new JSONObject(response.toString())
                                .optString("message", "Logout failed");

                        runOnUiThread(() ->
                                Toast.makeText(AdminDashboardActivity.this, errorMessage, Toast.LENGTH_SHORT).show()
                        );
                    } catch (Exception ex) {
                        runOnUiThread(() ->
                                Toast.makeText(AdminDashboardActivity.this, "Logout failed: Unexpected response", Toast.LENGTH_SHORT).show()
                        );
                    }
                }

            } catch (IOException e) {
                Log.e("LogoutError", "Network error: " + e.getMessage());
                runOnUiThread(() ->
                        Toast.makeText(AdminDashboardActivity.this,
                                "Network error during logout. Please try again.",
                                Toast.LENGTH_SHORT).show()
                );
            } catch (Exception e) {
                Log.e("LogoutError", "Error: " + e.getMessage());
                runOnUiThread(() ->
                        Toast.makeText(AdminDashboardActivity.this,
                                "Error during logout: " + e.getMessage(),
                                Toast.LENGTH_SHORT).show()
                );
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }

}
