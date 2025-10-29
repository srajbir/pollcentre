package com.pollcentre.servlet;

import com.pollcentre.util.DBConnection;
import org.json.JSONObject;
import java.io.*;
import java.sql.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.*;

@WebServlet("/register")
public class RegisterServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        // === Allow Android app access ===
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "POST");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type");

        // === JSON response type ===
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        // === Read JSON input from Android app ===
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = request.getReader()) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        }

        JSONObject reqJson = new JSONObject(sb.toString());
        String email = reqJson.optString("email");
        String username = reqJson.optString("username");
        String password = reqJson.optString("password");
        String confirmPassword = reqJson.optString("confirm_password"); // 👈 added

        JSONObject resJson = new JSONObject();

        // === Validation ===
        if (email.isEmpty() || username.isEmpty() || password.isEmpty() || confirmPassword.isEmpty()) {
            resJson.put("status", "error");
            resJson.put("message", "Email, username, password, or confirm password missing");
            response.getWriter().write(resJson.toString());
            return;
        }

        // Email format validation
        Pattern emailPattern = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
        Matcher matcher = emailPattern.matcher(email);
        if (!matcher.matches()) {
            resJson.put("status", "error");
            resJson.put("message", "Invalid email format");
            response.getWriter().write(resJson.toString());
            return;
        }

        // Optional: Password strength check
        if (password.length() < 6) {
            resJson.put("status", "error");
            resJson.put("message", "Password must be at least 6 characters long");
            response.getWriter().write(resJson.toString());
            return;
        }

        // Password match check
        if (!password.equals(confirmPassword)) {
            resJson.put("status", "error");
            resJson.put("message", "Passwords do not match");
            response.getWriter().write(resJson.toString());
            return;
        }

        // === Database insertion ===
        try (Connection conn = DBConnection.getConnection()) {

            // Check if email or username already exists
            String checkSql = "SELECT COUNT(*) FROM users WHERE email=? OR username=?";
            PreparedStatement checkPs = conn.prepareStatement(checkSql);
            checkPs.setString(1, email);
            checkPs.setString(2, username);
            ResultSet rs = checkPs.executeQuery();

            if (rs.next() && rs.getInt(1) > 0) {
                resJson.put("status", "error");
                resJson.put("message", "Email or username already exists");
            } else {
                String sql = "INSERT INTO users (email, username, password) VALUES (?, ?, ?)";
                PreparedStatement ps = conn.prepareStatement(sql);
                ps.setString(1, email);
                ps.setString(2, username);
                ps.setString(3, password);

                int rows = ps.executeUpdate();

                if (rows > 0) {
                    resJson.put("status", "success");
                    resJson.put("message", "Voter registered successfully");
                } else {
                    resJson.put("status", "error");
                    resJson.put("message", "Registration failed, try again");
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
            resJson.put("status", "error");
            resJson.put("message", "Database error: " + e.getMessage());
        }

        // === Send JSON response ===
        try (PrintWriter out = response.getWriter()) {
            out.print(resJson.toString());
            out.flush();
        }
    }
}
