package com.pollcentre.servlet;

import com.pollcentre.util.DBConnection;
import org.json.JSONObject;
import java.io.*;
import java.sql.*;
import java.util.regex.Pattern;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.*;

@WebServlet("/update")
public class UpdateServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "POST");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type");

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        JSONObject resJson = new JSONObject();

        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute("user_id") == null) {
            resJson.put("status", "error");
            resJson.put("message", "Unauthorized: Please log in first");
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.getWriter().write(resJson.toString());
            return;
        }

        int userId = (Integer) session.getAttribute("user_id");

        // === Read JSON input ===
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = request.getReader()) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        }

        JSONObject reqJson = new JSONObject(sb.toString());
        String username = reqJson.optString("username", "").trim();
        String email = reqJson.optString("email", "").trim();
        String password = reqJson.optString("password", "").trim();
        String newPassword = reqJson.optString("new_password", "").trim();
        String confirmPassword = reqJson.optString("confirm_password", "").trim();

        // === Basic validation ===
        if (username.isEmpty() && email.isEmpty() && newPassword.isEmpty()) {
            resJson.put("status", "error");
            resJson.put("message", "At least one field (username, email, or new password) is required");
            response.getWriter().write(resJson.toString());
            return;
        }

        if (password.isEmpty()) {
            resJson.put("status", "error");
            resJson.put("message", "Current password is required for any update");
            response.getWriter().write(resJson.toString());
            return;
        }

        if (!email.isEmpty()) {
            Pattern emailPattern = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
            if (!emailPattern.matcher(email).matches()) {
                resJson.put("status", "error");
                resJson.put("message", "Invalid email format");
                response.getWriter().write(resJson.toString());
                return;
            }
        }

        if (!newPassword.isEmpty()) {
            if (newPassword.length() < 6) {
                resJson.put("status", "error");
                resJson.put("message", "New password must be at least 6 characters");
                response.getWriter().write(resJson.toString());
                return;
            }
            if (!newPassword.equals(confirmPassword)) {
                resJson.put("status", "error");
                resJson.put("message", "New passwords do not match");
                response.getWriter().write(resJson.toString());
                return;
            }
        }

        try (Connection conn = DBConnection.getConnection()) {

            // ✅ Step 1: Verify current password FIRST
            String verifySql = "SELECT user_id FROM users WHERE user_id = ? AND password = ?";
            try (PreparedStatement verifyPs = conn.prepareStatement(verifySql)) {
                verifyPs.setInt(1, userId);
                verifyPs.setString(2, password);
                ResultSet verifyRs = verifyPs.executeQuery();

                if (!verifyRs.next()) {
                    // Stop here if password is wrong
                    resJson.put("status", "error");
                    resJson.put("message", "Current password is incorrect");
                    response.getWriter().write(resJson.toString());
                    return;
                }
            }

            // ✅ Step 2: Check if username/email already taken
            if (!username.isEmpty() || !email.isEmpty()) {
                String checkSql = "SELECT user_id FROM users WHERE (username = ? OR email = ?) AND user_id != ?";
                try (PreparedStatement checkPs = conn.prepareStatement(checkSql)) {
                    checkPs.setString(1, username.isEmpty() ? "-" : username);
                    checkPs.setString(2, email.isEmpty() ? "-" : email);
                    checkPs.setInt(3, userId);
                    ResultSet rs = checkPs.executeQuery();

                    if (rs.next()) {
                        resJson.put("status", "error");
                        resJson.put("message", "Username or email already taken");
                        response.getWriter().write(resJson.toString());
                        return;
                    }
                }
            }

            // ✅ Step 3: Build dynamic update query
            StringBuilder sqlBuilder = new StringBuilder("UPDATE users SET ");
            int paramCount = 0;
            if (!username.isEmpty()) {
                sqlBuilder.append("username = ?");
                paramCount++;
            }
            if (!email.isEmpty()) {
                if (paramCount > 0) sqlBuilder.append(", ");
                sqlBuilder.append("email = ?");
                paramCount++;
            }
            if (!newPassword.isEmpty()) {
                if (paramCount > 0) sqlBuilder.append(", ");
                sqlBuilder.append("password = ?");
                paramCount++;
            }
            sqlBuilder.append(" WHERE user_id = ?");

            try (PreparedStatement ps = conn.prepareStatement(sqlBuilder.toString())) {
                int paramIndex = 1;
                if (!username.isEmpty()) ps.setString(paramIndex++, username);
                if (!email.isEmpty()) ps.setString(paramIndex++, email);
                if (!newPassword.isEmpty()) ps.setString(paramIndex++, newPassword);
                ps.setInt(paramIndex, userId);

                int rows = ps.executeUpdate();

                if (rows > 0) {
                    resJson.put("status", "success");
                    resJson.put("message", "Profile updated successfully");

                    if (!username.isEmpty()) {
                        session.setAttribute("username", username);
                    }
                } else {
                    resJson.put("status", "error");
                    resJson.put("message", "No changes made");
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
            resJson.put("status", "error");
            resJson.put("message", "Database error: " + e.getMessage());
        }

        response.getWriter().write(resJson.toString());
    }
}
