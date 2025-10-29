package com.pollcentre.servlet;

import com.pollcentre.util.DBConnection;
import org.json.JSONObject;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.*;
import java.io.*;
import java.sql.*;

@WebServlet("/vote")
public class VoteServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "POST");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type");

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        JSONObject res = new JSONObject();

        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute("user_id") == null) {
            res.put("status", "error");
            res.put("message", "Unauthorized: Please log in first");
            response.getWriter().write(res.toString());
            return;
        }

        int userId = (int) session.getAttribute("user_id");

        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = request.getReader()) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
        }
        JSONObject req = new JSONObject(sb.toString());

        int pollId = req.getInt("poll_id");
        int optionId = req.getInt("option_id");

        try (Connection conn = DBConnection.getConnection()) {
            // ✅ Check if already voted
            PreparedStatement check = conn.prepareStatement(
                    "SELECT 1 FROM votes WHERE user_id=? AND poll_id=?");
            check.setInt(1, userId);
            check.setInt(2, pollId);
            ResultSet rs = check.executeQuery();
            if (rs.next()) {
                res.put("status", "error");
                res.put("message", "You have already voted in this poll.");
                response.getWriter().write(res.toString());
                return;
            }

            // ✅ Insert vote
            PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO votes (user_id, poll_id, option_id) VALUES (?, ?, ?)");
            ps.setInt(1, userId);
            ps.setInt(2, pollId);
            ps.setInt(3, optionId);
            ps.executeUpdate();

            res.put("status", "success");
            res.put("message", "Vote recorded successfully!");

        } catch (SQLException e) {
            e.printStackTrace();
            res.put("status", "error");
            res.put("message", "Database error: " + e.getMessage());
        }

        response.getWriter().write(res.toString());
    }
}
