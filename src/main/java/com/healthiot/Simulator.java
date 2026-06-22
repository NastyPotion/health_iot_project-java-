package com.healthiot;

import com.google.gson.JsonObject;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttMessage;

public class Simulator {
    public static void main(String[] args) {
        try {
            MqttClient client = new MqttClient("tcp://localhost:1883", "java_simulator_01");
            client.connect();
            System.out.println("🚀 Simulator Started...");

            while (true) {
                // Simulate User 101
                JsonObject hrData = new JsonObject();
                hrData.addProperty("value", (int) (Math.random() * 80) + 40); // Random HR 60-100
                hrData.addProperty("hrv", 45);
                
                JsonObject stepData = new JsonObject();
                stepData.addProperty("steps", (int) (Math.random() * 100) + 50);

                publish(client, "health/101/heart_rate", hrData.toString());
                publish(client, "health/101/steps", stepData.toString());
                publish(client, "health/102/heart_rate", hrData.toString());
                publish(client, "health/102/steps", stepData.toString());
                publish(client, "health/103/heart_rate", hrData.toString());
                publish(client, "health/103/steps", stepData.toString());

                System.out.println("📤 Published data for User 101,102,103");
                Thread.sleep(5000); // Wait 5 seconds
            }
        } catch (Exception e) { e.printStackTrace(); }
    }

    private static void publish(MqttClient client, String topic, String payload) throws Exception {
        MqttMessage message = new MqttMessage(payload.getBytes());
        message.setQos(1);
        client.publish(topic, message);
    }
}