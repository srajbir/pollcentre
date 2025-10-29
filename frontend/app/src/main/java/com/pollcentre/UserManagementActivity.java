package com.pollcentre;

import android.app.AlertDialog;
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
import java.util.*;

public class UserManagementActivity extends AppCompatActivity {

    private RecyclerView rvUsers;
    private UserAdapter adapter;
    private List<User> userList = new ArrayList<>();
    private EditText etSearch;
    private Button btnSearch;
    private FloatingActionButton btnAddUser;

    private String sessionId;
    private static final String SERVER_URL = main_url.main_url + "/user-management";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_user_management);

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

        rvUsers = findViewById(R.id.rvUsers);
        etSearch = findViewById(R.id.etSearch);
        btnAddUser = findViewById(R.id.btnAddUser);
        btnSearch = findViewById(R.id.btnSearch);

        adapter = new UserAdapter(this, userList, new UserAdapter.OnUserActionListener() {
            @Override
            public void onEdit(User user) {
                showUserDialog(user, true);
            }

            @Override
            public void onDelete(User user) {
                confirmDelete(user);
            }
        });

        rvUsers.setLayoutManager(new LinearLayoutManager(this));
        rvUsers.setAdapter(adapter);

        btnSearch.setOnClickListener(v -> {
            String query = etSearch.getText().toString();
            loadUsers(query);
        });

        btnAddUser.setOnClickListener(v -> showUserDialog(null, false));

        loadUsers(null);
    }

    // ===== Load Users =====
    private void loadUsers(String searchQuery) {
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
                    JSONArray users = json.getJSONArray("users");
                    userList.clear();

                    for (int i = 0; i < users.length(); i++) {
                        JSONObject u = users.getJSONObject(i);
                        User user = new User();
                        user.user_id = u.getInt("user_id");
                        user.email = u.getString("email");
                        user.username = u.getString("username");
                        user.role = u.getString("role");
                        user.created_at = u.getString("created_at");
                        userList.add(user);
                    }

                    runOnUiThread(() -> adapter.notifyDataSetChanged());
                } else {
                    runOnUiThread(() ->
                            Toast.makeText(this, json.optString("message", "Failed to fetch users"), Toast.LENGTH_SHORT).show());
                }
            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(() ->
                        Toast.makeText(this, "Failed to load users", Toast.LENGTH_SHORT).show());
            }
        }).start();
    }

    // ===== Dialog for Create/Edit =====
    private void showUserDialog(User existingUser, boolean isEdit) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(isEdit ? "Edit User" : "Create User");

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(50, 30, 50, 10);

        EditText etEmail = new EditText(this);
        etEmail.setHint("Email");

        EditText etUsername = new EditText(this);
        etUsername.setHint("Username");

        EditText etPassword = new EditText(this);
        etPassword.setHint("Password (only for new users)");
        etPassword.setInputType(android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);

        Spinner spRole = new Spinner(this);
        ArrayAdapter<String> roleAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item,
                new String[]{"voter", "admin"});
        spRole.setAdapter(roleAdapter);

        layout.addView(etEmail);
        layout.addView(etUsername);
        if (!isEdit) layout.addView(etPassword);
        layout.addView(spRole);
        builder.setView(layout);

        if (isEdit && existingUser != null) {
            etEmail.setText(existingUser.email);
            etUsername.setText(existingUser.username);
            spRole.setSelection(existingUser.role.equals("admin") ? 1 : 0);
        }

        builder.setPositiveButton(isEdit ? "Update" : "Create", (d, w) -> {
            String email = etEmail.getText().toString().trim();
            String username = etUsername.getText().toString().trim();
            String password = etPassword.getText().toString().trim();
            String role = spRole.getSelectedItem().toString();

            if (email.isEmpty() || username.isEmpty() || (!isEdit && password.isEmpty())) {
                Toast.makeText(this, "All fields required", Toast.LENGTH_SHORT).show();
                return;
            }

            JSONObject req = new JSONObject();
            try {
                if (isEdit) req.put("user_id", existingUser.user_id);
                req.put("email", email);
                req.put("username", username);
                req.put("role", role);
                if (!isEdit) req.put("password", password);
            } catch (Exception ignored) {}

            sendUserRequest(isEdit ? "PUT" : "POST", req);
        });

        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    // ===== Delete User =====
    private void confirmDelete(User user) {
        new AlertDialog.Builder(this)
                .setTitle("Confirm Delete")
                .setMessage("Delete this user?")
                .setPositiveButton("Yes", (d, w) -> {
                    JSONObject req = new JSONObject();
                    try {
                        req.put("user_id", user.user_id);
                    } catch (Exception ignored) {}
                    sendUserRequest("DELETE", req);
                })
                .setNegativeButton("No", null)
                .show();
    }

    // ===== Send POST/PUT/DELETE =====
    private void sendUserRequest(String method, JSONObject reqJson) {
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
                    if (res.optString("status").equals("success")) loadUsers(null);
                });
            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(() -> Toast.makeText(this, "Operation failed", Toast.LENGTH_SHORT).show());
            }
        }).start();
    }
}
