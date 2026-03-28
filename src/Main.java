import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import handleQuiz.QuizHandler;
import handleUser.UserHandler;
import java.io.*;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class Main {
    private static Path projectRoot;
    private static Path uiDir;

    public static void main(String[] args) throws Exception {
        initializeProjectPaths();
        
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 3000), 0);

        server.createContext("/", e -> serveFile(e, uiDir.resolve("login.html").toString()));
        server.createContext("/login",      UserHandler::handleLogin);
        server.createContext("/admin",      e -> serveFile(e, uiDir.resolve("admin.html").toString()));
        server.createContext("/quiz",       e -> serveFile(e, uiDir.resolve("quiz.html").toString()));

        // Static assets
        server.createContext("/style.css",  e -> serveFile(e, uiDir.resolve("style.css").toString()));
        server.createContext("/script.js",  e -> serveFile(e, uiDir.resolve("script.js").toString()));

        // API endpoints (JSON)
        server.createContext("/api/quiz/save",     QuizHandler::saveQuiz);
        server.createContext("/api/quiz/get",      QuizHandler::getQuiz);
        server.createContext("/api/quiz/submit",   QuizHandler::submitQuiz);
        server.createContext("/api/scores",        QuizHandler::getScores);

        server.setExecutor(null);
        server.start();
        System.out.println("\n" + "=".repeat(50));
        System.out.println("✓ Server started at http://localhost:3000");
        System.out.println("✓ Working directory: " + Paths.get(System.getProperty("user.dir")).toAbsolutePath());
        System.out.println("✓ UI directory: " + uiDir.toAbsolutePath());
        System.out.println("=".repeat(50) + "\n");
    }

    public static void serveFile(HttpExchange exchange, String filePath) throws IOException {
        File file = new File(filePath);
        byte[] res;
        String contentType = getContentType(filePath);

        if (file.exists() && file.isFile()) {
            try {
                res = new FileInputStream(file).readAllBytes();
                exchange.getResponseHeaders().set("Content-Type", contentType);
                exchange.sendResponseHeaders(200, res.length);
                OutputStream op = exchange.getResponseBody();
                op.write(res);
                op.close();
            } catch (IOException e) {
                sendError(exchange, 500, "Server Error: " + e.getMessage());
            }
        } else {
            sendError(exchange, 404, "404 Not Found: " + filePath);
        }
    }

    private static void sendError(HttpExchange exchange, int code, String message) throws IOException {
        byte[] response = message.getBytes();
        exchange.sendResponseHeaders(code, response.length);
        OutputStream os = exchange.getResponseBody();
        os.write(response);
        os.close();
    }

    static String getContentType(String path) {
        if (path.endsWith(".css")) return "text/css";
        if (path.endsWith(".js"))  return "application/javascript";
        if (path.endsWith(".json")) return "application/json";
        return "text/html";
    }

    private static void initializeProjectPaths() {
        Path currentDir = Paths.get(System.getProperty("user.dir"));
        
        // Try current directory first
        projectRoot = currentDir;
        uiDir = projectRoot.resolve("ui");
        
        // If not found, try parent directory
        if (!Files.exists(uiDir)) {
            projectRoot = currentDir.getParent();
            if (projectRoot != null) {
                uiDir = projectRoot.resolve("ui");
            }
        }
        
        // Fallback: if still not found, log warning but continue
        if (!Files.exists(uiDir)) {
            System.err.println("⚠ Warning: UI directory not found!");
            System.err.println("  Checked: " + currentDir.resolve("ui"));
            System.err.println("  Checked: " + (projectRoot != null ? projectRoot.resolve("ui") : "N/A"));
            System.err.println("  Current working directory: " + currentDir);
            uiDir = currentDir.resolve("ui"); // Use best guess
        } else {
            System.out.println("✓ UI directory found at: " + uiDir.toAbsolutePath());
        }
        
        projectRoot = uiDir.getParent();
    }
}
