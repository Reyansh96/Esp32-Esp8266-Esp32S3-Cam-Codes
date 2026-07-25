#include <Wire.h>
#include <Adafruit_GFX.h>
#include <Adafruit_SSD1306.h>
#include <TinyGPS++.h>
#include <HardwareSerial.h>

#define SCREEN_WIDTH 128
#define SCREEN_HEIGHT 64
Adafruit_SSD1306 display(SCREEN_WIDTH, SCREEN_HEIGHT, &Wire, -1);

// GPS setup
static const int RXPin = 18, TXPin = 19; // GPS -> ESP32
static const uint32_t GPSBaud = 9600;

TinyGPSPlus gps;
HardwareSerial SerialGPS(1);

void setup() {
  Serial.begin(115200);
  SerialGPS.begin(GPSBaud, SERIAL_8N1, RXPin, TXPin);

  // OLED init
  if(!display.begin(SSD1306_SWITCHCAPVCC, 0x3C)) {
    Serial.println(F("SSD1306 allocation failed"));
    for(;;);
  }
  display.clearDisplay();
  display.setTextColor(SSD1306_WHITE);
  display.setTextSize(1);
  display.setCursor(0, 0);
  display.println("Initializing GPS...");
  display.display();

  delay(2000);
}

void loop() {
  // Feed GPS data
  while (SerialGPS.available() > 0) {
    gps.encode(SerialGPS.read());
  }

  display.clearDisplay();
  display.setTextSize(1);
  display.setCursor(0, 0);

  if (gps.location.isValid()) {
    // Display latitude and longitude
    display.print("Lat: ");
    display.println(gps.location.lat(), 6);
    display.print("Lon: ");
    display.println(gps.location.lng(), 6);

    // Display date and time (if available)
    if (gps.date.isValid() && gps.time.isValid()) {
      display.setCursor(0, 40);
      display.printf("Date: %02d/%02d/%04d", gps.date.day(), gps.date.month(), gps.date.year());
      display.setCursor(0, 52);
      display.printf("Time: %02d:%02d:%02d", gps.time.hour(), gps.time.minute(), gps.time.second());
    }
  } else {
    display.setCursor(0, 0);
    display.println("Waiting for GPS...");
    display.setCursor(0, 20);
    display.println("Move to open area 🌤️");
  }

  display.display();
  delay(1000);
}
