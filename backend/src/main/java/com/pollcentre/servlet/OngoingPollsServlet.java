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

@WebServlet("/ongoing")
public class OngoingPollsServlet extends HttpServlet {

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

        int userId = (int) session.getAttribute("user_id");

        // ✅ Read JSON request
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = request.getReader()) {
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
        }

        JSONObject reqJson = new JSONObject(sb.toString());
        String searchTerm = reqJson.optString("searchTerm", "").trim();

        try (Connection conn = DBConnection.getConnection()) {
            StringBuilder sql = new StringBuilder(
                "SELECT p.poll_id, p.title, p.description, p.status, " +
                "p.start_time, p.end_time, o.option_id, o.option_text, " +
                "IF(v.user_id IS NULL, 0, 1) AS has_voted " +
                "FROM polls p " +
                "JOIN options o ON p.poll_id = o.poll_id " +
                "LEFT JOIN votes v ON p.poll_id = v.poll_id AND v.user_id = ? " +
                "WHERE p.status = 'ongoing' "
            );

            List<Object> params = new ArrayList<>();
            params.add(userId);

            // ✅ Apply search filter
            if (!searchTerm.isEmpty()) {
                sql.append("AND (p.title LIKE ? OR p.description LIKE ? OR " +
                        "CAST(p.start_time AS CHAR) LIKE ? OR CAST(p.end_time AS CHAR) LIKE ?) ");
                for (int i = 0; i < 4; i++) {
                    params.add("%" + searchTerm + "%");
                }
            }

            sql.append("ORDER BY p.created_at DESC");

            PreparedStatement ps = conn.prepareStatement(sql.toString());
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }

            ResultSet rs = ps.executeQuery();
            Map<Integer, JSONObject> pollMap = new LinkedHashMap<>();

            while (rs.next()) {
                int pollId = rs.getInt("poll_id");

                if (!pollMap.containsKey(pollId)) {
                    JSONObject pollJson = new JSONObject();
                    pollJson.put("poll_id", pollId);
                    pollJson.put("title", rs.getString("title"));
                    pollJson.put("description", rs.getString("description"));
                    pollJson.put("status", rs.getString("status"));
                    pollJson.put("start_time", rs.getString("start_time"));
                    pollJson.put("end_time", rs.getString("end_time"));
                    pollJson.put("has_voted", rs.getInt("has_voted") == 1);
                    pollJson.put("options", new JSONArray());
                    pollMap.put(pollId, pollJson);
                }

                JSONObject option = new JSONObject();
                option.put("option_id", rs.getInt("option_id"));
                option.put("option_text", rs.getString("option_text"));

                pollMap.get(pollId).getJSONArray("options").put(option);
            }

            resJson.put("status", "success");
            resJson.put("polls", new JSONArray(pollMap.values()));

        } catch (SQLException e) {
            e.printStackTrace();
            resJson.put("status", "error");
            resJson.put("message", "Database error: " + e.getMessage());
        }

        response.getWriter().write(resJson.toString());
    }
}
