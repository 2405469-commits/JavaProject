package handleUser;

import com.sun.net.httpserver.HttpExchange;
import db.DBConnection;
import java.io.*;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.HashMap;
import java.util.Map;

public class UserHandler {

    public static void handleLogin(HttpExchange e) throws IOException {
        if (!e.getRequestMethod().equalsIgnoreCase("POST")) {
            redirect(e, "/");
            return;
        }

        String body = new String(e.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        Map<String, String> params = parseForm(body);

        String username = params.getOrDefault("username", "").trim();
        String password = params.getOrDefault("password", "").trim();

        if (username.isEmpty() || password.isEmpty()) {
            redirectWithError(e, "Username and password required.");
            return;
        }

        // Admin shortcut — no DB check needed
        if (username.equals("admin") && password.equals("admin")) {
            redirect(e, "/admin");
            return;
        }

        try (Connection con = DBConnection.get()) {
            ensureTableExists(con);

            PreparedStatement find = con.prepareStatement(
                    "SELECT password FROM users WHERE username = ?");
            find.setString(1, username);
            ResultSet rs = find.executeQuery();

            if (rs.next()) {
                // User exists — check password
                String stored = rs.getString("password");
                if (stored.equals(password)) {
                    // Redirect with username as query param
                    redirect(e, "/quiz?user=" + java.net.URLEncoder.encode(username, "UTF-8"));
                } else {
                    redirectWithError(e, "Wrong password.");
                }
            } else {
                // New user — create and log in
                PreparedStatement insert = con.prepareStatement(
                        "INSERT INTO users (username, password) VALUES (?, ?)");
                insert.setString(1, username);
                insert.setString(2, password);
                insert.executeUpdate();

                // Redirect with username as query param
                redirect(e, "/quiz?user=" + java.net.URLEncoder.encode(username, "UTF-8"));
            }

        } catch (SQLException ex) {
            ex.printStackTrace();
            sendText(e, 500, "DB error: " + ex.getMessage());
        }
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    static void ensureTableExists(Connection con) throws SQLException {
        con.createStatement().execute("""
                    CREATE TABLE IF NOT EXISTS users (
                        id       INT AUTO_INCREMENT PRIMARY KEY,
                        username VARCHAR(100) NOT NULL UNIQUE,
                        password VARCHAR(100) NOT NULL
                    )
                """);
    }

    static Map<String, String> parseForm(String body) throws UnsupportedEncodingException {
        Map<String, String> map = new HashMap<>();
        for (String pair : body.split("&")) {
            String[] kv = pair.split("=", 2);
            if (kv.length == 2) {
                map.put(
                        URLDecoder.decode(kv[0], "UTF-8"),
                        URLDecoder.decode(kv[1], "UTF-8"));
            }
        }
        return map;
    }

    static void redirect(HttpExchange e, String location) throws IOException {
        e.getResponseHeaders().set("Location", location);
        e.sendResponseHeaders(302, -1);
        e.getResponseBody().close();
    }

    static void redirectWithError(HttpExchange e, String msg) throws IOException {
        String encoded = java.net.URLEncoder.encode(msg, "UTF-8");
        e.getResponseHeaders().set("Location", "/?error=" + encoded);
        e.sendResponseHeaders(302, -1);
        e.getResponseBody().close();
    }

    static void sendText(HttpExchange e, int code, String text) throws IOException {
        byte[] b = text.getBytes();
        e.sendResponseHeaders(code, b.length);
        e.getResponseBody().write(b);
        e.getResponseBody().close();
    }
}
