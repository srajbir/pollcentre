package com.pollcentre.servlet;

import com.pollcentre.util.DBConnection;
import org.json.JSONArray;
import org.json.JSONObject;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.*;
import java.io.*;
import java.sql.*;
import java.util.*;

@WebServlet("/result")
public class ResultServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        // ✅ Allow Android app access
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "POST");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type");

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        JSONObject resJson = new JSONObject();

        // ✅ Validate session
        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute("user_id") == null) {
            resJson.put("status", "error");
            resJson.put("message", "Unauthorized: Please log in first");
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.getWriter().write(resJson.toString());
            return;
        }

        String role = (String) session.getAttribute("role");

        // ✅ Read input JSON
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = request.getReader()) {
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
        }

        JSONObject reqJson = new JSONObject(sb.toString());
        String searchTerm = reqJson.optString("searchTerm", "").trim();

        try (Connection conn = DBConnection.getConnection()) {

            StringBuilder sql = new StringBuilder(
                "SELECT " +
                "p.poll_id, p.title, p.description, p.status, p.start_time, p.end_time, " +
                "o.option_id, o.option_text, COUNT(v.vote_id) AS total_votes " +
                "FROM polls p " +
                "JOIN options o ON p.poll_id = o.poll_id " +
                "LEFT JOIN votes v ON o.option_id = v.option_id "
            );

            // ✅ Apply filters
            List<Object> params = new ArrayList<>();
            boolean whereAdded = false;

            // Role-based visibility
            if (role.equalsIgnoreCase("voter")) {
                sql.append("WHERE p.status = 'finished' ");
                whereAdded = true;
            }

            // ✅ Search term filter (title, description, date)
            if (!searchTerm.isEmpty()) {
                sql.append(whereAdded ? "AND " : "WHERE ");
                sql.append("(" +
                        "p.title LIKE ? OR " +
                        "p.description LIKE ? OR " +
                        "CAST(p.start_time AS CHAR) LIKE ? OR " +
                        "CAST(p.end_time AS CHAR) LIKE ?" +
                        ") ");
                params.add("%" + searchTerm + "%");
                params.add("%" + searchTerm + "%");
                params.add("%" + searchTerm + "%");
                params.add("%" + searchTerm + "%");
            }

            sql.append("GROUP BY p.poll_id, o.option_id ORDER BY p.created_at DESC");

            try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                for (int i = 0; i < params.size(); i++) {
                    ps.setObject(i + 1, params.get(i));
                }

                ResultSet rs = ps.executeQuery();

                // ✅ Process result set
                Map<Integer, JSONObject> pollMap = new LinkedHashMap<>();

                while (rs.next()) {
                    int pollId = rs.getInt("poll_id");

                    // Create poll JSON if new
                    if (!pollMap.containsKey(pollId)) {
                        JSONObject pollJson = new JSONObject();
                        pollJson.put("poll_id", pollId);
                        pollJson.put("title", rs.getString("title"));
                        pollJson.put("description", rs.getString("description"));
                        pollJson.put("status", rs.getString("status"));
                        pollJson.put("start_time", rs.getString("start_time"));
                        pollJson.put("end_time", rs.getString("end_time"));
                        pollJson.put("options", new JSONArray());
                        pollMap.put(pollId, pollJson);
                    }

                    // Add options with vote counts
                    JSONObject optionJson = new JSONObject();
                    optionJson.put("option_id", rs.getInt("option_id"));
                    optionJson.put("option_text", rs.getString("option_text"));
                    optionJson.put("total_votes", rs.getInt("total_votes"));

                    pollMap.get(pollId).getJSONArray("options").put(optionJson);
                }

                JSONArray pollList = new JSONArray(pollMap.values());

                resJson.put("status", "success");
                resJson.put("total", pollList.length());
                resJson.put("polls", pollList);
            }

        } catch (SQLException e) {
            e.printStackTrace();
            resJson.put("status", "error");
            resJson.put("message", "Database error: " + e.getMessage());
        }

        response.getWriter().write(resJson.toString());
    }
}
