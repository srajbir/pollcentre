package com.pollcentre;

import androidx.appcompat.app.AppCompatActivity;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.Toast;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import org.json.JSONObject;
import java.io.*;
import java.net.*;

public class ProfileActivity extends AppCompatActivity {

    private TextInputEditText etUsername, etEmail, etPassword, etNewPassword, etConfirmNewPassword;
    private MaterialButton btnUpdate, btnLogout;
    private MaterialToolbar toolbarProfile;
    private String sessionId;

    private static final String BASE_URL = main_url.main_url;
    private static final String UPDATE_URL = BASE_URL + "/update";
    private static final String LOGOUT_URL = BASE_URL + "/logout";
    
    private static final String PREF_NAME = "PollCentrePrefs";
    private static final String SESSION_KEY = "session_id";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        // Load session ID from SharedPreferences
        sessionId = getSharedPreferences(PREF_NAME, MODE_PRIVATE)
                .getString(SESSION_KEY, "");

        // === Bind Views ===
        toolbarProfile = findViewById(R.id.toolbarProfile);
        etUsername = findViewById(R.id.etUsername);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        etNewPassword = findViewById(R.id.etNewPassword);
        etConfirmNewPassword = findViewById(R.id.etConfirmNewPassword);
        btnUpdate = findViewById(R.id.btnUpdate);
        btnLogout = findViewById(R.id.btnLogout);

        // === Toolbar Setup ===
        toolbarProfile.setNavigationOnClickListener(v -> finish());

        // === Update Button Click ===
        btnUpdate.setOnClickListener(v -> updateProfile());

        // === Logout Button Click ===
        btnLogout.setOnClickListener(v -> logoutUser());
    }

    // ========================
    // 🔹 Update Profile Method
    // ========================
    private void updateProfile() {
        String username = etUsername.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString().trim();
        String newPassword = etNewPassword.getText().toString().trim();
        String confirmPassword = etConfirmNewPassword.getText().toString().trim();

        // Input validation
        if (username.isEmpty() && email.isEmpty() && newPassword.isEmpty()) {
            Toast.makeText(this, "Please enter at least one field to update", Toast.LENGTH_SHORT).show();
            return;
        }

        // Current password is required for any changes
        if (password.isEmpty()) {
            Toast.makeText(this, "Please enter your current password to make changes", Toast.LENGTH_SHORT).show();
            return;
        }

        // Additional password validation for password change
        if (!newPassword.isEmpty()) {
            if (!newPassword.equals(confirmPassword)) {
                Toast.makeText(this, "New passwords do not match", Toast.LENGTH_SHORT).show();
                return;
            }
            if (newPassword.length() < 6) {
                Toast.makeText(this, "New password must be at least 6 characters", Toast.LENGTH_SHORT).show();
                return;
            }
            if (newPassword.equals(password)) {
                Toast.makeText(this, "New password must be different from current password", Toast.LENGTH_SHORT).show();
                return;
            }
        }

        new Thread(() -> {
            try {
                URL url = new URL(UPDATE_URL);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setRequestProperty("Cookie", "JSESSIONID=" + sessionId);
                conn.setDoOutput(true);

                // === Create JSON Request ===
                JSONObject reqJson = new JSONObject();
                reqJson.put("username", username);
                reqJson.put("email", email);
                reqJson.put("password", password);
                reqJson.put("new_password", newPassword);
                reqJson.put("confirm_password", confirmPassword);

                // === Write to Server ===
                try (OutputStream os = conn.getOutputStream()) {
                    byte[] input = reqJson.toString().getBytes("utf-8");
                    os.write(input, 0, input.length);
                }

                // === Get Response ===
                int responseCode = conn.getResponseCode();
                InputStream responseStream = responseCode == HttpURLConnection.HTTP_OK ?
                        conn.getInputStream() : conn.getErrorStream();

                BufferedReader reader = new BufferedReader(new InputStreamReader(responseStream));
                StringBuilder response = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }
                reader.close();

                JSONObject jsonResponse = new JSONObject(response.toString());
                final String message = jsonResponse.optString("message", "Unknown error occurred");
                final boolean isSuccess = jsonResponse.optString("status", "error").equals("success");

                runOnUiThread(() -> {
                    Toast.makeText(ProfileActivity.this, message, Toast.LENGTH_SHORT).show();
                    if (isSuccess) {
                        // Clear fields
                        etUsername.setText("");
                        etEmail.setText("");
                        etPassword.setText("");
                        etNewPassword.setText("");
                        etConfirmNewPassword.setText("");
                    }
                });

                conn.disconnect();

            } catch (Exception e) {
                Log.e("UpdateError", "Error: " + e.getMessage());
                runOnUiThread(() ->
                        Toast.makeText(ProfileActivity.this,
                                "Error updating profile: " + e.getMessage(),
                                Toast.LENGTH_SHORT).show()
                );
            }
        }).start();
    }

    // ========================
    // 🔹 Logout User Method
    // ========================
    // ========================
    private void logoutUser() {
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
                        Toast.makeText(ProfileActivity.this, "Logged out successfully", Toast.LENGTH_SHORT).show();

                        // ✅ Navigate safely to MainActivity
                        Intent intent = new Intent(ProfileActivity.this, MainActivity.class);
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
                                Toast.makeText(ProfileActivity.this, errorMessage, Toast.LENGTH_SHORT).show()
                        );
                    } catch (Exception ex) {
                        runOnUiThread(() ->
                                Toast.makeText(ProfileActivity.this, "Logout failed: Unexpected response", Toast.LENGTH_SHORT).show()
                        );
                    }
                }

            } catch (IOException e) {
                Log.e("LogoutError", "Network error: " + e.getMessage());
                runOnUiThread(() ->
                        Toast.makeText(ProfileActivity.this,
                                "Network error during logout. Please try again.",
                                Toast.LENGTH_SHORT).show()
                );
            } catch (Exception e) {
                Log.e("LogoutError", "Error: " + e.getMessage());
                runOnUiThread(() ->
                        Toast.makeText(ProfileActivity.this,
                                "Error during logout: " + e.getMessage(),
                                Toast.LENGTH_SHORT).show()
                );
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }

}