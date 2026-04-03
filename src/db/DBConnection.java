package db;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DBConnection {
    private static final String DB_NAME = "cse7";
    private static Path dbPath;
    
    static {
        // Initialize database path
        Path currentDir = Paths.get(System.getProperty("user.dir"));
        dbPath = currentDir.resolve(DB_NAME);
        
        // If db directory not in current dir, check parent
        if (!dbPath.getParent().toFile().exists()) {
            Path parentDir = currentDir.getParent();
            if (parentDir != null) {
                dbPath = parentDir.resolve(DB_NAME);
            }
        }
        
        // Ensure parent directory exists
        try {
            Files.createDirectories(dbPath.getParent());
        } catch (Exception e) {
            System.err.println("Warning: Could not create database directory: " + e.getMessage());
        }
    }
    
    private static final String URL  = "jdbc:h2:" + System.getProperty("user.dir") + "/" + DB_NAME;
    private static final String USER = "";
    private static final String PASS = "";

    public static Connection get() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASS);
    }
}
