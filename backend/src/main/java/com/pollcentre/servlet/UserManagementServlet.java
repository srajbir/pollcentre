package com.pollcentre.servlet;

import com.pollcentre.util.DBConnection;
import org.json.JSONArray;
import org.json.JSONObject;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.*;
import java.io.*;
import java.sql.*;

@WebServlet("/user-management")
public class UserManagementServlet extends HttpServlet {

    // =================== GET: List/Search Users (Admin Only) ===================
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        HttpSession session = request.getSession(false);
        JSONObject result = new JSONObject();

        // ✅ Admin-only authentication
        if (session == null || !"admin".equals(session.getAttribute("role"))) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            result.put("status", "error");
            result.put("message", "Unauthorized access. Admins only.");
            response.getWriter().write(result.toString());
            return;
        }

        JSONArray usersArray = new JSONArray();

        try (Connection conn = DBConnection.getConnection()) {
            String search = request.getParameter("search");
            String sql;
            PreparedStatement ps;

            if (search != null && !search.trim().isEmpty()) {
                sql = "SELECT user_id, email, username, role, created_at " +
                      "FROM users WHERE email LIKE ? OR username LIKE ? ORDER BY created_at DESC";
                ps = conn.prepareStatement(sql);
                String searchPattern = "%" + search.trim() + "%";
                ps.setString(1, searchPattern);
                ps.setString(2, searchPattern);
            } else {
                sql = "SELECT user_id, email, username, role, created_at FROM users ORDER BY created_at DESC";
                ps = conn.prepareStatement(sql);
            }

            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                JSONObject user = new JSONObject();
                user.put("user_id", rs.getInt("user_id"));
                user.put("email", rs.getString("email"));
                user.put("username", rs.getString("username"));
                user.put("role", rs.getString("role"));
                user.put("created_at", rs.getString("created_at"));
                usersArray.put(user);
            }

            result.put("status", "success");
            result.put("users", usersArray);

        } catch (SQLException e) {
            e.printStackTrace();
            result.put("status", "error");
            result.put("message", "Failed to fetch users: " + e.getMessage());
        }

        response.getWriter().write(result.toString());
    }


    // =================== POST: Create New User ===================
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        processAdminRequest(request, response, "create");
    }

    // =================== PUT: Update User ===================
    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        processAdminRequest(request, response, "update");
    }

    // =================== DELETE: Delete User ===================
    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        processAdminRequest(request, response, "delete");
    }


    // =================== Shared Logic ===================
    private void processAdminRequest(HttpServletRequest request, HttpServletResponse response, String action)
            throws IOException {

        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type");
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        JSONObject res = new JSONObject();
        HttpSession session = request.getSession(false);

        if (session == null || !"admin".equals(session.getAttribute("role"))) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            res.put("status", "error");
            res.put("message", "Unauthorized access. Admins only.");
            response.getWriter().write(res.toString());
            return;
        }

        // === Read JSON Body ===
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = request.getReader()) {
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
        }
        JSONObject reqJson = new JSONObject(sb.toString());

        try (Connection conn = DBConnection.getConnection()) {

            // === Validation Helpers ===
            java.util.function.Predicate<String> isValidEmail = (email) ->
                    email != null && email.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

            java.util.function.Predicate<String> isStrongPassword = (pass) ->
                    pass != null && pass.length() >= 6;

            if ("create".equals(action)) {

                String email = reqJson.optString("email", "").trim();
                String username = reqJson.optString("username", "").trim();
                String password = reqJson.optString("password", "").trim();
                String role = reqJson.optString("role", "voter").trim();

                if (email.isEmpty() || username.isEmpty() || password.isEmpty()) {
                    throw new Exception("All fields are required.");
                }
                if (!isValidEmail.test(email)) throw new Exception("Invalid email format.");
                if (!isStrongPassword.test(password)) throw new Exception("Password must be at least 6 characters.");
                if (!role.equals("admin") && !role.equals("voter")) throw new Exception("Invalid role specified.");

                // Check duplicates
                PreparedStatement check = conn.prepareStatement("SELECT COUNT(*) FROM users WHERE email=? OR username=?");
                check.setString(1, email);
                check.setString(2, username);
                ResultSet rs = check.executeQuery();
                if (rs.next() && rs.getInt(1) > 0)
                    throw new Exception("Email or username already exists.");

                // Insert new user
                PreparedStatement ps = conn.prepareStatement("INSERT INTO users (email, username, password, role) VALUES (?, ?, ?, ?)");
                ps.setString(1, email);
                ps.setString(2, username);
                ps.setString(3, password); // 🔒 You can later add hashing (e.g., BCrypt)
                ps.setString(4, role);
                ps.executeUpdate();

                res.put("status", "success");
                res.put("message", "User created successfully.");

            } else if ("update".equals(action)) {

                int userId = reqJson.optInt("user_id", -1);
                String email = reqJson.optString("email", "").trim();
                String username = reqJson.optString("username", "").trim();
                String role = reqJson.optString("role", "").trim();

                if (userId <= 0) throw new Exception("Invalid user ID.");
                if (email.isEmpty() || username.isEmpty() || role.isEmpty())
                    throw new Exception("Email, username, and role are required.");
                if (!isValidEmail.test(email)) throw new Exception("Invalid email format.");
                if (!role.equals("admin") && !role.equals("voter")) throw new Exception("Invalid role.");

                // Update user
                PreparedStatement ps = conn.prepareStatement(
                        "UPDATE users SET email=?, username=?, role=? WHERE user_id=?");
                ps.setString(1, email);
                ps.setString(2, username);
                ps.setString(3, role);
                ps.setInt(4, userId);
                ps.executeUpdate();

                res.put("status", "success");
                res.put("message", "User updated successfully.");

            } else if ("delete".equals(action)) {

                int userId = reqJson.optInt("user_id", -1);
                if (userId <= 0) throw new Exception("Invalid user ID.");

                // Prevent self-deletion
                int currentAdminId = (Integer) session.getAttribute("user_id");
                if (userId == currentAdminId)
                    throw new Exception("Admins cannot delete their own account.");

                PreparedStatement ps = conn.prepareStatement("DELETE FROM users WHERE user_id=?");
                ps.setInt(1, userId);
                ps.executeUpdate();

                res.put("status", "success");
                res.put("message", "User deleted successfully.");
            }

        } catch (Exception e) {
            e.printStackTrace();
            res.put("status", "error");
            res.put("message", e.getMessage());
        }

        response.getWriter().write(res.toString());
    }
}
