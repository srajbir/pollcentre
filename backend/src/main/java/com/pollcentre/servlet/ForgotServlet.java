package com.pollcentre.servlet;

import com.pollcentre.util.DBConnection;
import org.json.JSONObject;
import java.io.*;
import java.sql.*;
import java.util.regex.*;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.*;

@WebServlet("/forgot")
public class ForgotServlet extends HttpServlet {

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
        String newPassword = reqJson.optString("new_password");
        String confirmPassword = reqJson.optString("confirm_password");

        JSONObject resJson = new JSONObject();

        // === Validation ===
        if (email.isEmpty() || username.isEmpty() || newPassword.isEmpty() || confirmPassword.isEmpty()) {
            resJson.put("status", "error");
            resJson.put("message", "Email, username, new password, or confirm password missing");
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

        // Password strength check
        if (newPassword.length() < 6) {
            resJson.put("status", "error");
            resJson.put("message", "Password must be at least 6 characters long");
            response.getWriter().write(resJson.toString());
            return;
        }

        // Password match check
        if (!newPassword.equals(confirmPassword)) {
            resJson.put("status", "error");
            resJson.put("message", "Passwords do not match");
            response.getWriter().write(resJson.toString());
            return;
        }

        // === Database check & update ===
        try (Connection conn = DBConnection.getConnection()) {

            // Verify user exists
            String checkSql = "SELECT * FROM users WHERE email=? AND username=?";
            PreparedStatement checkPs = conn.prepareStatement(checkSql);
            checkPs.setString(1, email);
            checkPs.setString(2, username);
            ResultSet rs = checkPs.executeQuery();

            if (rs.next()) {
                // Update password
                String updateSql = "UPDATE users SET password=? WHERE email=? AND username=?";
                PreparedStatement updatePs = conn.prepareStatement(updateSql);
                updatePs.setString(1, newPassword);
                updatePs.setString(2, email);
                updatePs.setString(3, username);

                int rows = updatePs.executeUpdate();

                if (rows > 0) {
                    resJson.put("status", "success");
                    resJson.put("message", "Password updated successfully");
                } else {
                    resJson.put("status", "error");
                    resJson.put("message", "Password update failed, try again");
                }

            } else {
                resJson.put("status", "error");
                resJson.put("message", "Invalid username or email");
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
