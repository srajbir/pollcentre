package com.pollcentre.servlet;

import com.pollcentre.util.DBConnection;
import org.json.JSONArray;
import org.json.JSONObject;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.*;
import java.io.*;
import java.sql.*;
import java.time.LocalDateTime;

@WebServlet("/poll-management")
public class PollManagementServlet extends HttpServlet {

    // ================= GET (Admin only): List polls + options =================
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        HttpSession session = request.getSession(false);
        JSONObject result = new JSONObject();

        if (session == null || !"admin".equals(session.getAttribute("role"))) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            result.put("status", "error");
            result.put("message", "Unauthorized access. Admins only.");
            response.getWriter().write(result.toString());
            return;
        }

        JSONArray pollsArray = new JSONArray();
        try (Connection conn = DBConnection.getConnection()) {

            // ✅ Auto update statuses before fetching
            String updateStatus = "UPDATE polls SET status = CASE WHEN end_time <= NOW() THEN 'finished' ELSE 'ongoing' END";
            conn.prepareStatement(updateStatus).executeUpdate();

            // ✅ Check if search query provided
            String search = request.getParameter("search");
            String sqlPolls;
            PreparedStatement psPolls;

            if (search != null && !search.trim().isEmpty()) {
                sqlPolls = "SELECT poll_id, title, description, status, start_time, end_time " +
                           "FROM polls WHERE title LIKE ? OR description LIKE ? " +
                           "ORDER BY created_at DESC";
                psPolls = conn.prepareStatement(sqlPolls);
                String searchPattern = "%" + search.trim() + "%";
                psPolls.setString(1, searchPattern);
                psPolls.setString(2, searchPattern);
            } else {
                sqlPolls = "SELECT poll_id, title, description, status, start_time, end_time FROM polls ORDER BY created_at DESC";
                psPolls = conn.prepareStatement(sqlPolls);
            }

            ResultSet rsPolls = psPolls.executeQuery();
            while (rsPolls.next()) {
                JSONObject poll = new JSONObject();
                int pollId = rsPolls.getInt("poll_id");
                poll.put("poll_id", pollId);
                poll.put("title", rsPolls.getString("title"));
                poll.put("description", rsPolls.getString("description"));
                poll.put("status", rsPolls.getString("status"));
                poll.put("start_time", rsPolls.getString("start_time"));
                poll.put("end_time", rsPolls.getString("end_time"));

                // Fetch options
                JSONArray optionsArray = new JSONArray();
                PreparedStatement psOpt = conn.prepareStatement("SELECT option_id, option_text FROM options WHERE poll_id = ?");
                psOpt.setInt(1, pollId);
                ResultSet rsOpt = psOpt.executeQuery();
                while (rsOpt.next()) {
                    JSONObject opt = new JSONObject();
                    opt.put("option_id", rsOpt.getInt("option_id"));
                    opt.put("option_text", rsOpt.getString("option_text"));
                    optionsArray.put(opt);
                }
                poll.put("options", optionsArray);
                pollsArray.put(poll);
            }

            result.put("status", "success");
            result.put("polls", pollsArray);

        } catch (Exception e) {
            e.printStackTrace();
            result.put("status", "error");
            result.put("message", "Failed to fetch polls: " + e.getMessage());
        }

        response.getWriter().write(result.toString());
    }


    // ================= POST: Create New Poll + Options =================
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        processAdminRequest(request, response, "create");
    }

    // ================= PUT: Edit Existing Poll + Options =================
    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        processAdminRequest(request, response, "update");
    }

    // ================= DELETE: Delete Poll (cascade deletes options) =================
    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        processAdminRequest(request, response, "delete");
    }

    // ================= Shared Logic =================
    private void processAdminRequest(HttpServletRequest request, HttpServletResponse response, String action)
            throws IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        JSONObject res = new JSONObject();

        HttpSession session = request.getSession(false);
        if (session == null || !"admin".equals(session.getAttribute("role"))) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            res.put("status", "error");
            res.put("message", "Unauthorized access. Only admins can manage polls.");
            response.getWriter().write(res.toString());
            return;
        }

        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = request.getReader()) {
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
        }

        JSONObject reqJson = new JSONObject(sb.toString());
        try (Connection conn = DBConnection.getConnection()) {

            LocalDateTime now = LocalDateTime.now();

            // Utility lambda: parse datetime safely
            java.util.function.Function<String, Timestamp> parseDateTime = (dt) -> {
                if (dt == null || dt.trim().isEmpty()) return null;
                dt = dt.trim().replace("T", " "); // support both yyyy-MM-ddTHH:mm and yyyy-MM-dd HH:mm
                try {
                    // append ":00" only if missing seconds
                    if (dt.matches("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}$")) dt += ":00";
                    return Timestamp.valueOf(dt);
                } catch (Exception e) {
                    throw new RuntimeException("Invalid datetime format. Expected yyyy-MM-dd HH:mm or yyyy-MM-ddTHH:mm");
                }
            };

            if ("create".equals(action)) {
                String title = reqJson.optString("title", "").trim();
                String description = reqJson.optString("description", "").trim();
                JSONArray options = reqJson.optJSONArray("options");
                String startTime = reqJson.optString("start_time", "").trim();
                String endTime = reqJson.optString("end_time", "").trim();

                if (title.isEmpty()) throw new Exception("Poll title is required.");
                if (options == null || options.length() < 2)
                    throw new Exception("At least two options are required.");

                Timestamp startTs = parseDateTime.apply(startTime);
                Timestamp endTs = parseDateTime.apply(endTime);

                String status = (endTs != null && endTs.before(Timestamp.valueOf(now))) ? "finished" : "ongoing";

                // === Insert poll ===
                String insertPoll = "INSERT INTO polls (title, description, created_by, start_time, end_time, status) VALUES (?, ?, ?, ?, ?, ?)";
                PreparedStatement psPoll = conn.prepareStatement(insertPoll, Statement.RETURN_GENERATED_KEYS);
                psPoll.setString(1, title);
                psPoll.setString(2, description);
                psPoll.setInt(3, (Integer) session.getAttribute("user_id"));
                psPoll.setTimestamp(4, startTs);
                psPoll.setTimestamp(5, endTs);
                psPoll.setString(6, status);
                psPoll.executeUpdate();

                ResultSet rs = psPoll.getGeneratedKeys();
                int pollId = rs.next() ? rs.getInt(1) : -1;

                // === Insert options ===
                String insertOpt = "INSERT INTO options (poll_id, option_text) VALUES (?, ?)";
                PreparedStatement psOpt = conn.prepareStatement(insertOpt);
                for (int i = 0; i < options.length(); i++) {
                    String optText = options.getString(i).trim();
                    if (!optText.isEmpty()) {
                        psOpt.setInt(1, pollId);
                        psOpt.setString(2, optText);
                        psOpt.addBatch();
                    }
                }
                psOpt.executeBatch();

                res.put("status", "success");
                res.put("message", "Poll created successfully.");

            } else if ("update".equals(action)) {
                int pollId = reqJson.optInt("poll_id", -1);
                if (pollId <= 0) throw new Exception("Invalid poll ID.");

                String title = reqJson.optString("title", "").trim();
                String description = reqJson.optString("description", "").trim();
                JSONArray options = reqJson.optJSONArray("options");
                String startTime = reqJson.optString("start_time", "").trim();
                String endTime = reqJson.optString("end_time", "").trim();

                Timestamp startTs = parseDateTime.apply(startTime);
                Timestamp endTs = parseDateTime.apply(endTime);

                String status = (endTs != null && endTs.before(Timestamp.valueOf(now))) ? "finished" : "ongoing";

                // === Update poll ===
                PreparedStatement psUpdate = conn.prepareStatement(
                        "UPDATE polls SET title=?, description=?, start_time=?, end_time=?, status=? WHERE poll_id=?");
                psUpdate.setString(1, title);
                psUpdate.setString(2, description);
                psUpdate.setTimestamp(3, startTs);
                psUpdate.setTimestamp(4, endTs);
                psUpdate.setString(5, status);
                psUpdate.setInt(6, pollId);
                psUpdate.executeUpdate();

                // === Refresh options ===
                PreparedStatement psDel = conn.prepareStatement("DELETE FROM options WHERE poll_id=?");
                psDel.setInt(1, pollId);
                psDel.executeUpdate();

                if (options != null && options.length() >= 2) {
                    PreparedStatement psOpt = conn.prepareStatement("INSERT INTO options (poll_id, option_text) VALUES (?, ?)");
                    for (int i = 0; i < options.length(); i++) {
                        String optText = options.getString(i).trim();
                        if (!optText.isEmpty()) {
                            psOpt.setInt(1, pollId);
                            psOpt.setString(2, optText);
                            psOpt.addBatch();
                        }
                    }
                    psOpt.executeBatch();
                }

                res.put("status", "success");
                res.put("message", "Poll updated successfully.");

            } else if ("delete".equals(action)) {
                int pollId = reqJson.optInt("poll_id", -1);
                if (pollId <= 0) throw new Exception("Invalid poll ID.");

                PreparedStatement ps = conn.prepareStatement("DELETE FROM polls WHERE poll_id=?");
                ps.setInt(1, pollId);
                ps.executeUpdate();

                res.put("status", "success");
                res.put("message", "Poll deleted successfully.");
            }

        } catch (Exception e) {
            e.printStackTrace();
            res.put("status", "error");
            res.put("message", e.getMessage());
        }

        response.getWriter().write(res.toString());
    }
}
