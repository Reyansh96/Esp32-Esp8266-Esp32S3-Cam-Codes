#include "esp_camera.h"
#include <WiFi.h>
#include <WiFiClientSecure.h>
#include <HTTPClient.h>
#include <base64.h>
#include <ArduinoJson.h>
#include <Arduino.h>
#include <AudioOutputI2S.h>
#include <ESP8266SAM.h>

AudioOutputI2S out;
ESP8266SAM sam;

// --- USER CONFIGURATION ---
const char* ssid = "Reyansh";
const char* password = "12345678";
const char* api_key = "YOUR_API_KEY"; 

const char* server_url = "https://integrate.api.nvidia.com/v1/chat/completions";

// AI-Thinker Camera Pin Map
#define PWDN_GPIO_NUM  -1
#define RESET_GPIO_NUM -1
#define XCLK_GPIO_NUM  15
#define SIOD_GPIO_NUM  4
#define SIOC_GPIO_NUM  5
#define Y2_GPIO_NUM 11
#define Y3_GPIO_NUM 9
#define Y4_GPIO_NUM 8
#define Y5_GPIO_NUM 10
#define Y6_GPIO_NUM 12
#define Y7_GPIO_NUM 18
#define Y8_GPIO_NUM 17
#define Y9_GPIO_NUM 16
#define VSYNC_GPIO_NUM 6
#define HREF_GPIO_NUM  7
#define PCLK_GPIO_NUM  13

void setup() {
  Serial.begin(115200);

  // MAX98357 pins
  out.SetPinout(41, 42, 40);
  // Volume
  out.SetGain(1);

  Serial.setDebugOutput(true);

  // 1. Camera Config
  camera_config_t config;
  config.ledc_channel = LEDC_CHANNEL_0;
  config.ledc_timer = LEDC_TIMER_0;
  config.pin_d0 = Y2_GPIO_NUM;
  config.pin_d1 = Y3_GPIO_NUM;
  config.pin_d2 = Y4_GPIO_NUM;
  config.pin_d3 = Y5_GPIO_NUM;
  config.pin_d4 = Y6_GPIO_NUM;
  config.pin_d5 = Y7_GPIO_NUM;
  config.pin_d6 = Y8_GPIO_NUM;
  config.pin_d7 = Y9_GPIO_NUM;
  config.pin_xclk = XCLK_GPIO_NUM;
  config.pin_pclk = PCLK_GPIO_NUM;
  config.pin_vsync = VSYNC_GPIO_NUM;
  config.pin_href = HREF_GPIO_NUM;
  config.pin_sscb_sda = SIOD_GPIO_NUM;
  config.pin_sscb_scl = SIOC_GPIO_NUM;
  config.pin_pwdn = PWDN_GPIO_NUM;
  config.pin_reset = RESET_GPIO_NUM;
  config.xclk_freq_hz = 20000000;
  config.pixel_format = PIXFORMAT_JPEG;
  config.fb_location = CAMERA_FB_IN_PSRAM;
  config.grab_mode = CAMERA_GRAB_LATEST;
  
  // Lowering resolution is KEY to preventing Error -11
  config.frame_size = FRAMESIZE_QQVGA;
  config.jpeg_quality = 20;
  config.fb_count = 1;

  esp_err_t err = esp_camera_init(&config);
  if (err != ESP_OK) {
    Serial.printf("Camera init failed: 0x%x", err);
    return;
  }

  // 2. Connect WiFi
  WiFi.begin(ssid, password);
  Serial.print("Connecting to WiFi");
  while (WiFi.status() != WL_CONNECTED) {
    delay(500);
    Serial.print(".");
  }
  Serial.println("\nWiFi Connected!");

  // 3. Process
  captureAndSend();
}

void captureAndSend() {
  camera_fb_t * fb = esp_camera_fb_get();
  if(!fb) {
    Serial.println("Camera capture failed");
    return;
  }

  Serial.println("Encoding image...");
  String base64Image = base64::encode(fb->buf, fb->len);
  esp_camera_fb_return(fb); 

  WiFiClientSecure *client = new WiFiClientSecure;
  if(client) {
    client->setInsecure();
    
    HTTPClient http;
    http.begin(*client, server_url);
    http.setTimeout(30000);
    
    http.addHeader("Content-Type", "application/json");
    http.addHeader("Authorization", String("Bearer ") + api_key);

    String jsonBody = "{\"model\": \"meta/llama-3.2-11b-vision-instruct\", \"messages\": [{\"role\": \"user\", \"content\": [{\"type\": \"text\", \"text\": \"Describe this briefly.\"}, {\"type\": \"image_url\", \"image_url\": {\"url\": \"data:image/jpeg;base64," + base64Image + "\"}}]}], \"max_tokens\": 150}";

    Serial.println("Sending to AI...");
    int httpResponseCode = http.POST(jsonBody);

    if (httpResponseCode > 0) {
      String response = http.getString();
      
      // --- PARSING START ---
      DynamicJsonDocument doc(4096); // Allocate memory for the JSON parser
      DeserializationError error = deserializeJson(doc, response);

      if (!error) {
        // Extract only the message content
        const char* aiText = doc["choices"][0]["message"]["content"];
        
        Serial.println("\n--- AI DESCRIPTION ---");
        if (aiText) {
          Serial.println(aiText);
          delay(1000);
          sam.Say(&out,aiText);
        } else {
          Serial.println("Error: Could not find content field in response.");
        }
        Serial.println("----------------------\n");
      } else {
        Serial.print("JSON Parsing failed: ");
        Serial.println(error.f_str());
        // If parsing fails, print raw response to see why
        Serial.println(response);
      }
      // --- PARSING END ---

    } else {
      Serial.printf("Error Code: %d\n", httpResponseCode);
    }
    http.end();
    delete client;
  }
}

void loop() {}