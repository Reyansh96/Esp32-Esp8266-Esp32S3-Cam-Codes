#include <Wire.h>
#include <Adafruit_GFX.h>
#include <Adafruit_SSD1306.h>
#include <WiFi.h>
#include "time.h"

#define SCREEN_WIDTH 128
#define SCREEN_HEIGHT 64
Adafruit_SSD1306 display(SCREEN_WIDTH, SCREEN_HEIGHT, &Wire, -1);

// Wi-Fi credentials
const char* ssid     = "Reyansh";
const char* password = "12345678";

// Timezone setup
const long gmtOffset_sec = 19800; // +5:30 for India
const int daylightOffset_sec = 0;
const char* ntpServer = "pool.ntp.org";

void setup() {
  Serial.begin(115200);
  
  if(!display.begin(SSD1306_SWITCHCAPVCC, 0x3C)) { 
    Serial.println(F("SSD1306 allocation failed"));
    for(;;);
  }
  
  display.clearDisplay();
  display.setTextColor(SSD1306_WHITE);
  display.setTextSize(1);
  display.setCursor(0, 0);
  display.println("Connecting WiFi...");
  display.display();

  WiFi.begin(ssid, password);
  while (WiFi.status() != WL_CONNECTED) {
    delay(300);
    display.print(".");
    display.display();
  }

  display.clearDisplay();
  display.setCursor(0, 0);
  display.println("WiFi Connected!");
  display.display();

  configTime(gmtOffset_sec, daylightOffset_sec, ntpServer);
  delay(2000);
}

void loop() {
  struct tm timeinfo;
  if(!getLocalTime(&timeinfo)) {
    display.clearDisplay();
    display.setCursor(0,0);
    display.println("Time error!");
    display.display();
    delay(2000);
    return;
  }

  display.clearDisplay();

  // BIG TIME (HH:MM)
  display.setTextSize(3);
  display.setCursor(8, 10);
  display.printf("%02d:%02d", timeinfo.tm_hour, timeinfo.tm_min);

  // SMALL seconds
  display.setTextSize(1);
  display.setCursor(102, 22);
  display.printf("%02d", timeinfo.tm_sec);

  // DATE below
  display.setCursor(10, 50);
  display.printf("%02d/%02d/%04d", timeinfo.tm_mday, timeinfo.tm_mon + 1, timeinfo.tm_year + 1900);

  display.display();
  delay(1000);
}
