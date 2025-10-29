package com.pollcentre.servlet;

import com.pollcentre.util.DBConnection;
import org.json.JSONObject;
import java.io.*;
import java.sql.*;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.*;

@WebServlet("/login")
public class LoginServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        // Allow Android app access
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "POST");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type");

        // Set response type to JSON
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        // Read request body from Android app
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = request.getReader()) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        }

        JSONObject reqJson = new JSONObject(sb.toString());
        String username = reqJson.optString("username");
        String password = reqJson.optString("password");

        JSONObject resJson = new JSONObject();

        if (username.isEmpty() || password.isEmpty()) {
            resJson.put("status", "error");
            resJson.put("message", "Username or password missing");
            response.getWriter().write(resJson.toString());
            return;
        }

        try (Connection conn = DBConnection.getConnection()) {
            String sql = "SELECT user_id, email, username, role FROM users WHERE username=? AND password=?";
            PreparedStatement ps = conn.prepareStatement(sql);
            ps.setString(1, username);
            ps.setString(2, password);
            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                HttpSession session = request.getSession(true);
                session.setMaxInactiveInterval(30 * 60);

                session.setAttribute("user_id", rs.getInt("user_id"));
                session.setAttribute("username", rs.getString("username"));
                session.setAttribute("role", rs.getString("role"));

                resJson.put("status", "success");
                resJson.put("message", "Login successful");
                resJson.put("username", rs.getString("username"));
                resJson.put("role", rs.getString("role"));
                resJson.put("session_id", session.getId());
            } else {
                resJson.put("status", "error");
                resJson.put("message", "Invalid username or password");
            }

        } catch (SQLException e) {
            e.printStackTrace();
            resJson.put("status", "error");
            resJson.put("message", "Database error: " + e.getMessage());
        }

        // Send JSON response to Android
        try (PrintWriter out = response.getWriter()) {
            out.print(resJson.toString());
            out.flush();
        }
    }
}
