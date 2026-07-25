#include <WiFi.h>
#include <HTTPClient.h>
#include "esp_camera.h"
#include <ArduinoJson.h>

// =======================
// WiFi credentials
// =======================
const char* ssid = "Reyansh";          // Your WiFi name
const char* password = "12345678";      // Your WiFi password

// =======================
// Google Gemini API Key
// =======================
const String apiKey = "YOUR_API_KEY";  // Your Gemini API Key

// =======================
// Prompts for Gemini
// =======================
String prompts[] = 
{
  "Please explain this image or solve it if it is an equation or question"
};
int currentPromptIndex = 0;
bool flashEnabled = false;
bool isDisplayingResponse = false;

// =======================
// ESP32-CAM AI Thinker Pins
// =======================
#define PWDN_GPIO_NUM     32
#define RESET_GPIO_NUM    -1
#define XCLK_GPIO_NUM     0
#define SIOD_GPIO_NUM     26
#define SIOC_GPIO_NUM     27
#define Y9_GPIO_NUM       35
#define Y8_GPIO_NUM       34
#define Y7_GPIO_NUM       39
#define Y6_GPIO_NUM       36
#define Y5_GPIO_NUM       21
#define Y4_GPIO_NUM       19
#define Y3_GPIO_NUM       18
#define Y2_GPIO_NUM       5
#define VSYNC_GPIO_NUM    25
#define HREF_GPIO_NUM     23
#define PCLK_GPIO_NUM     22

#define BUTTON_PIN 12  // Button connected to GPIO12 

// =======================
// Base64 encoding table
// =======================
const char* base64_chars =
"ABCDEFGHIJKLMNOPQRSTUVWXYZ"
"abcdefghijklmnopqrstuvwxyz"
"0123456789+/";

// =======================
// Encode image to Base64
// =======================
String encodeImageToBase64(uint8_t* data, size_t length) {
  String base64 = "";
  int i = 0;
  uint8_t char_array_3[3];
  uint8_t char_array_4[4];

  while (length--) {
    char_array_3[i++] = *(data++);
    if (i == 3) {
      char_array_4[0] = (char_array_3[0] & 0xfc) >> 2;
      char_array_4[1] = ((char_array_3[0] & 0x03) << 4) + ((char_array_3[1] & 0xf0) >> 4);
      char_array_4[2] = ((char_array_3[1] & 0x0f) << 2) + ((char_array_3[2] & 0xc0) >> 6);
      char_array_4[3] = char_array_3[2] & 0x3f;

      for (i = 0; i < 4; i++) base64 += base64_chars[char_array_4[i]];
      i = 0;
    }
  }

  if (i) {
    for (int j = i; j < 3; j++) char_array_3[j] = '\0';

    char_array_4[0] = (char_array_3[0] & 0xfc) >> 2;
    char_array_4[1] = ((char_array_3[0] & 0x03) << 4) + ((char_array_3[1] & 0xf0) >> 4);
    char_array_4[2] = ((char_array_3[1] & 0x0f) << 2) + ((char_array_3[2] & 0xc0) >> 6);

    for (int j = 0; j < i + 1; j++) base64 += base64_chars[char_array_4[j]];
    while (i++ < 3) base64 += '=';
  }

  return base64;
}

// =======================
// WiFi + Camera Setup
// =======================
void setup() {
  Serial.begin(115200);
  Serial.println("Booting up...");

  // Configure pins
  pinMode(BUTTON_PIN, INPUT_PULLUP);
  Serial.println("Connecting to WiFi...");
  WiFi.begin(ssid, password);

  while (WiFi.status() != WL_CONNECTED) {
    delay(1000);
    Serial.print(".");
  }
  Serial.println("\nWiFi Connected!");
  Serial.print("IP Address: ");
  Serial.println(WiFi.localIP());

  // Camera configuration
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
  config.frame_size = FRAMESIZE_SVGA;
  config.jpeg_quality = 10;
  config.fb_count = 2;

  if (esp_camera_init(&config) != ESP_OK) {
    Serial.println("Camera init failed!");
    while (true);
  }
  Serial.println("Camera Initialized Successfully.");
}

// =======================
// Capture & Analyze Image
// =======================
void captureAndAnalyzeImage() {
  Serial.println("Capturing image...");

  camera_fb_t* fb = esp_camera_fb_get();
  if (!fb) {
    Serial.println("Camera capture failed!");
    return;
  }

  Serial.println("Image captured successfully.");

  // Convert image to Base64
  String base64Image = encodeImageToBase64(fb->buf, fb->len);

  esp_camera_fb_return(fb); // free memory
  if (base64Image.isEmpty()) {
    Serial.println("Base64 encoding failed!");
    return;
  }

  Serial.println("Sending image to Gemini...");
  AnalyzeImage(base64Image);
}

// =======================
// Analyze Image (Gemini)
// =======================
void AnalyzeImage(const String& base64Image) {
  String url = "data:image/jpeg;base64," + base64Image;
  String result;

  // Create JSON payload
  DynamicJsonDocument doc(4096);
  JsonArray contents = doc.createNestedArray("contents");
  JsonObject content = contents.createNestedObject();
  JsonArray parts = content.createNestedArray("parts");

  // Add text prompt
  JsonObject textPart = parts.createNestedObject();
  textPart["text"] = prompts[currentPromptIndex];

  // Add image
  JsonObject imagePart = parts.createNestedObject();
  JsonObject inlineData = imagePart.createNestedObject("inlineData");
  inlineData["mimeType"] = "image/jpeg";
  inlineData["data"] = base64Image;

  // Config
  JsonObject genConfig = doc.createNestedObject("generationConfig");
  genConfig["maxOutputTokens"] = 32768;

  String jsonPayload;
  serializeJson(doc, jsonPayload);

  if (sendPostRequest(jsonPayload, result)) {
    Serial.println("\n--- Gemini Raw Response ---");
    Serial.println(result);

    DynamicJsonDocument responseDoc(4096);
    deserializeJson(responseDoc, result);

    // Extract Gemini text response
    String responseContent = responseDoc["candidates"][0]["content"]["parts"][0]["text"].as<String>();
    Serial.println("\n--- Gemini Analysis Result ---");
    Serial.println(responseContent);
    Serial.println("-----------------------------------");

  } else {
    Serial.println("Error: Failed to get response from Gemini API.");
  }
}

// =======================
// Send HTTP POST Request
// =======================
bool sendPostRequest(const String& payload, String& result) {
  HTTPClient http;
  String apiUrl = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=" + apiKey;

  http.begin(apiUrl);
  http.addHeader("Content-Type", "application/json");
  http.setTimeout(20000);

  Serial.println("Sending POST request...");
  Serial.print("Payload Size: ");
  Serial.println(payload.length());

  int httpResponseCode = http.POST(payload);

  if (httpResponseCode > 0) {
    result = http.getString();
    Serial.print("HTTP Response Code: ");
    Serial.println(httpResponseCode);
    http.end();
    return true;
  } else {
    result = "HTTP request failed, response code: " + String(httpResponseCode);
    Serial.print("HTTP Error Code: ");
    Serial.println(httpResponseCode);
    Serial.println("Error Message: " + http.errorToString(httpResponseCode));
    http.end();
    return false;
  }
}

// =======================
// Main Loop
// =======================
void loop() {
  static unsigned long lastPress = 0;
  unsigned long currentMillis = millis();

  // Button press check with debounce
  if (digitalRead(BUTTON_PIN) == LOW && (currentMillis - lastPress > 500)) {
    Serial.println("Button Pressed! Starting capture...");
    captureAndAnalyzeImage();
    lastPress = currentMillis;
  }
}
