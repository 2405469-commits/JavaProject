package handleQuiz;

import com.sun.net.httpserver.HttpExchange;
import db.DBConnection;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.sql.*;

public class QuizHandler {

    // ------------------------------------------------------------------
    // Admin saves quiz  POST /api/quiz/save   body = raw JSON string
    // ------------------------------------------------------------------
    public static void saveQuiz(HttpExchange e) throws IOException {
        if (!e.getRequestMethod().equalsIgnoreCase("POST")) { methodNotAllowed(e); return; }

        String body = new String(e.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);

        try (Connection con = DBConnection.get()) {
            ensureQuizTable(con);
            ensureScoresTable(con);

            // clear old quiz
            con.createStatement().execute("DELETE FROM quiz");

            PreparedStatement ps = con.prepareStatement(
                "INSERT INTO quiz (data) VALUES (?)"
            );
            ps.setString(1, body);
            ps.executeUpdate();

            sendJson(e, 200, "{\"ok\":true}");

        } catch (SQLException ex) {
            ex.printStackTrace();
            sendJson(e, 500, "{\"error\":\"" + ex.getMessage() + "\"}");
        }
    }

    // ------------------------------------------------------------------
    // Student/anyone fetches quiz  GET /api/quiz/get
    // ------------------------------------------------------------------
    public static void getQuiz(HttpExchange e) throws IOException {
        try (Connection con = DBConnection.get()) {
            ensureQuizTable(con);

            ResultSet rs = con.createStatement().executeQuery("SELECT data FROM quiz LIMIT 1");
            if (rs.next()) {
                sendJson(e, 200, rs.getString("data"));
            } else {
                sendJson(e, 404, "{\"error\":\"No quiz set yet\"}");
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
            sendJson(e, 500, "{\"error\":\"" + ex.getMessage() + "\"}");
        }
    }

    // ------------------------------------------------------------------
    // Student submits answers  POST /api/quiz/submit
    // body = {"user":"alice","answers":[0,2,1,...]}
    // ------------------------------------------------------------------
    public static void submitQuiz(HttpExchange e) throws IOException {
        if (!e.getRequestMethod().equalsIgnoreCase("POST")) { methodNotAllowed(e); return; }

        String body = new String(e.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);

        // Parse username
        String user = extractJson(body, "user");
        String answersJson = extractArray(body, "answers");

        try (Connection con = DBConnection.get()) {
            ensureQuizTable(con);
            ensureScoresTable(con);

            // Get quiz from DB
            ResultSet rs = con.createStatement().executeQuery("SELECT data FROM quiz LIMIT 1");
            if (!rs.next()) {
                sendJson(e, 404, "{\"error\":\"No quiz available\"}");
                return;
            }
            String quizJson = rs.getString("data");

            // Score the answers
            int score = scoreAnswers(quizJson, answersJson);
            int total  = countQuestions(quizJson);

            // Upsert score
            PreparedStatement ps = con.prepareStatement("""
                MERGE INTO scores s
                USING dual
                ON (s.username = ?)
                WHEN MATCHED THEN
                    UPDATE SET s.score = ?, s.total = ?, s.submitted_at = CURRENT_TIMESTAMP
                WHEN NOT MATCHED THEN
                    INSERT (username, score, total) VALUES (?, ?, ?)
            """);
            ps.setString(1, user);
            ps.setInt(2, score);
            ps.setInt(3, total);
            ps.setString(4, user);
            ps.setInt(5, score);
            ps.setInt(6, total);
            ps.executeUpdate();

            sendJson(e, 200, "{\"score\":" + score + ",\"total\":" + total + "}");

        } catch (SQLException ex) {
            ex.printStackTrace();
            sendJson(e, 500, "{\"error\":\"" + ex.getMessage() + "\"}");
        }
    }

    // ------------------------------------------------------------------
    // Admin views scores  GET /api/scores
    // ------------------------------------------------------------------
    public static void getScores(HttpExchange e) throws IOException {
        try (Connection con = DBConnection.get()) {
            ensureScoresTable(con);

            ResultSet rs = con.createStatement().executeQuery(
                "SELECT username, score, total, submitted_at FROM scores ORDER BY score DESC"
            );

            StringBuilder sb = new StringBuilder("[");
            boolean first = true;
            while (rs.next()) {
                if (!first) sb.append(",");
                first = false;
                sb.append("{")
                  .append("\"user\":\"").append(rs.getString("username")).append("\",")
                  .append("\"score\":").append(rs.getInt("score")).append(",")
                  .append("\"total\":").append(rs.getInt("total")).append(",")
                  .append("\"at\":\"").append(rs.getString("submitted_at")).append("\"")
                  .append("}");
            }
            sb.append("]");

            sendJson(e, 200, sb.toString());

        } catch (SQLException ex) {
            ex.printStackTrace();
            sendJson(e, 500, "{\"error\":\"" + ex.getMessage() + "\"}");
        }
    }

    // ------------------------------------------------------------------
    // DB helpers
    // ------------------------------------------------------------------

    static void ensureQuizTable(Connection con) throws SQLException {
        con.createStatement().execute("""
            CREATE TABLE IF NOT EXISTS quiz (
                id   INT AUTO_INCREMENT PRIMARY KEY,
                data LONGTEXT NOT NULL
            )
        """);
    }

    static void ensureScoresTable(Connection con) throws SQLException {
        con.createStatement().execute("""
            CREATE TABLE IF NOT EXISTS scores (
                id           INT AUTO_INCREMENT PRIMARY KEY,
                username     VARCHAR(100) NOT NULL UNIQUE,
                score        INT NOT NULL,
                total        INT NOT NULL,
                submitted_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            )
        """);
    }

    // ------------------------------------------------------------------
    // Tiny JSON helpers (no external lib)
    // ------------------------------------------------------------------

    /**
     * Extracts a simple string value from flat JSON, e.g. "user":"alice"
     */
    static String extractJson(String json, String key) {
        String search = "\"" + key + "\":\"";
        int start = json.indexOf(search);
        if (start < 0) return "";
        start += search.length();
        int end = json.indexOf("\"", start);
        return end < 0 ? "" : json.substring(start, end);
    }

    /**
     * Extracts a JSON array value, e.g. "answers":[0,1,2]
     */
    static String extractArray(String json, String key) {
        String search = "\"" + key + "\":";
        int start = json.indexOf(search);
        if (start < 0) return "[]";
        start += search.length();
        int open = json.indexOf("[", start);
        if (open < 0) return "[]";
        int close = json.indexOf("]", open);
        return close < 0 ? "[]" : json.substring(open, close + 1);
    }

    /**
     * Counts correct answers.
     * Quiz JSON format: [{"q":"...","options":["a","b","c","d"],"answer":0}, ...]
     * answersJson: [0,2,1,...]
     */
    static int scoreAnswers(String quizJson, String answersJson) {
        int[] correct = parseAnswerField(quizJson);
        int[] given   = parseIntArray(answersJson);
        int score = 0;
        for (int i = 0; i < Math.min(correct.length, given.length); i++) {
            if (correct[i] == given[i]) score++;
        }
        return score;
    }

    static int countQuestions(String quizJson) {
        return parseAnswerField(quizJson).length;
    }

    /** Pulls every "answer": N value from the quiz JSON array */
    static int[] parseAnswerField(String json) {
        java.util.List<Integer> list = new java.util.ArrayList<>();
        String search = "\"answer\":";
        int idx = 0;
        while ((idx = json.indexOf(search, idx)) >= 0) {
            idx += search.length();
            int end = idx;
            while (end < json.length() && (Character.isDigit(json.charAt(end)))) end++;
            try { list.add(Integer.parseInt(json.substring(idx, end))); } catch (Exception ignored) {}
        }
        return list.stream().mapToInt(Integer::intValue).toArray();
    }

    static int[] parseIntArray(String json) {
        String inner = json.replaceAll("[\\[\\]\\s]", "");
        if (inner.isEmpty()) return new int[0];
        String[] parts = inner.split(",");
        int[] arr = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            try { arr[i] = Integer.parseInt(parts[i].trim()); } catch (Exception ignored) {}
        }
        return arr;
    }

    // ------------------------------------------------------------------
    // HTTP helpers
    // ------------------------------------------------------------------

    static void sendJson(HttpExchange e, int code, String json) throws IOException {
        byte[] b = json.getBytes(StandardCharsets.UTF_8);
        e.getResponseHeaders().set("Content-Type", "application/json");
        e.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        e.sendResponseHeaders(code, b.length);
        e.getResponseBody().write(b);
        e.getResponseBody().close();
    }

    static void methodNotAllowed(HttpExchange e) throws IOException {
        sendJson(e, 405, "{\"error\":\"Method not allowed\"}");
    }
}
