#include <WiFi.h>
#include <HTTPClient.h>
#include <ArduinoJson.h>
#include <Adafruit_GFX.h>
#include <Adafruit_SSD1306.h>
#include "driver/i2s.h"

// ====== WiFi Setup ======
const char* ssid = "Reyansh";
const char* password = "12345678";
String GEMINI_API_KEY = "YOUR_GEMINI_API_KEY";

// ====== OLED Setup ======
#define SCREEN_WIDTH 128
#define SCREEN_HEIGHT 64
Adafruit_SSD1306 display(SCREEN_WIDTH, SCREEN_HEIGHT, &Wire, -1);

// ====== I2S Setup (INMP441) ======
#define I2S_WS 15
#define I2S_SD 32
#define I2S_SCK 14
#define I2S_PORT I2S_NUM_0

void setupI2SMic() {
  i2s_config_t i2s_config = {
    .mode = i2s_mode_t(I2S_MODE_MASTER | I2S_MODE_RX),
    .sample_rate = 16000,
    .bits_per_sample = I2S_BITS_PER_SAMPLE_16BIT,
    .channel_format = I2S_CHANNEL_FMT_ONLY_LEFT,
    .communication_format = i2s_comm_format_t(I2S_COMM_FORMAT_I2S | I2S_COMM_FORMAT_I2S_MSB),
    .intr_alloc_flags = 0,
    .dma_buf_count = 8,
    .dma_buf_len = 1024,
    .use_apll = false
  };

  i2s_pin_config_t pin_config = {
    .bck_io_num = I2S_SCK,
    .ws_io_num = I2S_WS,
    .data_in_num = I2S_SD,
    .data_out_num = I2S_PIN_NO_CHANGE
  };

  i2s_driver_install(I2S_PORT, &i2s_config, 0, NULL);
  i2s_set_pin(I2S_PORT, &pin_config);
}

// ====== WiFi Setup ======
void setupWiFi() {
  WiFi.begin(ssid, password);
  while (WiFi.status() != WL_CONNECTED) {
    delay(500);
    Serial.print(".");
  }
  Serial.println("WiFi connected!");
}

// ====== Display Function ======
void showText(String text) {
  display.clearDisplay();
  display.setTextSize(1);
  display.setTextColor(SSD1306_WHITE);
  display.setCursor(0, 20);
  display.println(text);
  display.display();
}

// ====== Voice to Translation ======
String translateVoice() {
  // Read audio data from INMP441
  int16_t samples[1024];
  size_t bytesRead;
  i2s_read(I2S_PORT, (void*)samples, sizeof(samples), &bytesRead, portMAX_DELAY);

  // Normally: send audio bytes to Gemini API for speech recognition
  // Here: simulate translation request
  HTTPClient http;
  http.begin("https://generativelanguage.googleapis.com/v1beta/models/gemini-pro:generateContent?key=" + GEMINI_API_KEY);
  http.addHeader("Content-Type", "application/json");

  String requestBody = R"({
    "contents": [{
      "parts": [{
        "text": "Translate this speech (assume English) into Hindi: " + recognizedText

      }]
    }]
  })";

  int httpResponseCode = http.POST(requestBody);
  String response = http.getString();
  http.end();

  if (httpResponseCode == 200) {
    DynamicJsonDocument doc(2048);
    deserializeJson(doc, response);
    String translated = doc["candidates"][0]["content"]["parts"][0]["text"].as<String>();
    return translated;
  } else {
    return "Error!";
  }
}

void setup() {
  Serial.begin(115200);
  setupWiFi();
  setupI2SMic();

  if (!display.begin(SSD1306_SWITCHCAPVCC, 0x3C)) {
    Serial.println("OLED not found!");
    while (true);
  }

  display.clearDisplay();
  display.setTextSize(1);
  display.setTextColor(SSD1306_WHITE);
  display.setCursor(0, 10);
  display.println("Voice Translator");
  display.display();
  delay(2000);
}

void loop() {
  String translatedText = translateVoice();
  Serial.println(translatedText);
  showText(translatedText);
  delay(5000);
}
