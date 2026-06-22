package com.healthiot;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import org.bson.Document;
import org.eclipse.paho.client.mqttv3.*;
import org.neo4j.driver.*;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.time.Instant;

public class MqttSubscriber implements MqttCallback {
    private MongoClient mongoClient;
    private Driver neo4jDriver;

    public static void main(String[] args) {
        new MqttSubscriber().start();
    }

    public void start() {
        try {
            // 1. Init Databases
            mongoClient = MongoClients.create("mongodb://admin:password123@localhost:27017/?authSource=admin");
            neo4jDriver = GraphDatabase.driver("bolt://localhost:7687", AuthTokens.basic("neo4j", "password123"));

            // 2. Setup MQTT
            MqttClient client = new MqttClient("tcp://localhost:1883", "java_subscriber_01");
            client.setCallback(this);
            MqttConnectOptions options = new MqttConnectOptions();
            options.setAutomaticReconnect(true);
            client.connect(options);
            
            System.out.println(" Connected to MQTT Broker");
            client.subscribe("health/+/heart_rate", 1);
            client.subscribe("health/+/steps", 1);
            System.out.println("📡 Subscribed to topics. Waiting for data...");

        } catch (Exception e) { e.printStackTrace(); }
    }

    @Override
    public void messageArrived(String topic, MqttMessage message) {
        try {
            String[] parts = topic.split("/");
            int userId = Integer.parseInt(parts[1]);
            String dataType = parts[2];
            JsonObject json = JsonParser.parseString(new String(message.getPayload())).getAsJsonObject();

            System.out.println("📨 Received: User " + userId + " - " + dataType);

            if (dataType.equals("heart_rate")) {
                processHeartRate(userId, json);
            } else if (dataType.equals("steps")) {
                processSteps(userId, json);
            }
        } catch (Exception e) { e.printStackTrace(); }
    }

    private void processHeartRate(int userId, JsonObject data) throws Exception {
        int hr = data.get("value").getAsInt();
        String timestamp = Instant.now().toString();

        // Save to MongoDB
        MongoDatabase db = mongoClient.getDatabase("health_timeseries");
        MongoCollection<Document> collection = db.getCollection("heart_rate_readings");
        collection.insertOne(new Document("user_id", userId).append("heart_rate", hr).append("timestamp", timestamp));

        // Save to Neo4j
        try (Session session = neo4jDriver.session()) {
            session.run("MERGE (u:User {user_id: $id}) SET u.last_hr = $hr", 
                        Values.parameters("id", userId, "hr", hr));
            
            if (hr > 100 || hr < 60) {
                session.run("MATCH (u:User {user_id: $id}) CREATE (a:Alert {type: 'High HR', ts: $ts}) CREATE (u)-[:TRIGGERED]->(a)",
                            Values.parameters("id", userId, "ts", timestamp));
                saveAlertToSQL(userId, "Heart rate: " + hr + " bpm");
            }
        }
        System.out.println("✅ Processed Heart Rate for User " + userId);
    }

    private void processSteps(int userId, JsonObject data) {
        int steps = data.get("steps").getAsInt();
        try (Session session = neo4jDriver.session()) {
            session.run("MERGE (u:User {user_id: $id}) SET u.total_steps = coalesce(u.total_steps, 0) + $steps",
                        Values.parameters("id", userId, "steps", steps));
        }
        System.out.println("✅ Processed Steps for User " + userId);
    }

    private void saveAlertToSQL(int userId, String msg) {
        String url = "jdbc:postgresql://localhost:5432/health_db";
        String user = "admin";
        String password = "password123";
        
        try (Connection conn = DriverManager.getConnection(url, user, password);
             PreparedStatement pstmt = conn.prepareStatement("INSERT INTO health_alerts (user_id, message, severity) VALUES (?, ?, 'Warning')")) {
            pstmt.setInt(1, userId);
            pstmt.setString(2, msg);
            pstmt.executeUpdate();
        } catch (Exception e) { e.printStackTrace(); }
    }

    @Override public void connectionLost(Throwable cause) { System.out.println("Connection lost!"); }
    @Override public void deliveryComplete(IMqttDeliveryToken token) {}
}