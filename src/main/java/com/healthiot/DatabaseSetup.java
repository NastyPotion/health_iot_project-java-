package com.healthiot;

import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoDatabase;
import org.neo4j.driver.*;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;

public class DatabaseSetup {
    public static void main(String[] args) {
        setupSQL();
        setupMongoDB();
        setupNeo4j();
        System.out.println("✅ All databases initialized successfully!");
    }

    private static void setupSQL() {
        System.out.println("🔧 Setting up PostgreSQL...");
        // Connect to the Docker container
        String url = "jdbc:postgresql://localhost:5432/health_db";
        String user = "admin";
        String password = "password123";

        try (Connection conn = DriverManager.getConnection(url, user, password);
             Statement stmt = conn.createStatement()) {
            
            // PostgreSQL syntax for tables
            stmt.execute("CREATE TABLE IF NOT EXISTS users (user_id INT PRIMARY KEY, name VARCHAR(255), age INT)");
            stmt.execute("CREATE TABLE IF NOT EXISTS health_alerts (id SERIAL PRIMARY KEY, user_id INT, message TEXT, severity VARCHAR(50))");
            
            // PostgreSQL syntax for inserting (ON CONFLICT DO NOTHING prevents duplicates)
            stmt.execute("INSERT INTO users VALUES (101, 'John Doe', 30) ON CONFLICT (user_id) DO NOTHING");
            stmt.execute("INSERT INTO users VALUES (102, 'Jane Smith', 28) ON CONFLICT (user_id) DO NOTHING");
            stmt.execute("INSERT INTO users VALUES (103, 'Saif Trabelsi', 22) ON CONFLICT (user_id) DO NOTHING");
            
            System.out.println("✅ PostgreSQL tables created and users added.");
        } catch (Exception e) { e.printStackTrace(); }
    }

    private static void setupMongoDB() {
        System.out.println(" Setting up MongoDB...");
        try (MongoClient client = MongoClients.create("mongodb://admin:password123@localhost:27017/?authSource=admin")) {
            MongoDatabase db = client.getDatabase("health_timeseries");
            try { db.createCollection("heart_rate_readings"); } catch(Exception e) {}
            try { db.createCollection("daily_steps"); } catch(Exception e) {}
        } catch (Exception e) { e.printStackTrace(); }
    }

    private static void setupNeo4j() {
        System.out.println("🔧 Setting up Neo4j...");
        try (Driver driver = GraphDatabase.driver("bolt://localhost:7687", AuthTokens.basic("neo4j", "password123"))) {
            try (Session session = driver.session()) {
                session.run("CREATE CONSTRAINT user_id IF NOT EXISTS FOR (u:User) REQUIRE u.user_id IS UNIQUE");
                session.run("MERGE (u:User {user_id: 101}) SET u.name = 'John Doe', u.age = 30");
                session.run("MERGE (u:User {user_id: 102}) SET u.name = 'Jane Smith', u.age = 28");
                session.run("MERGE (u:User {user_id: 103}) SET u.name = 'Saif Trabelsi', u.age = 22");
            }
        } catch (Exception e) { e.printStackTrace(); }
    }
}