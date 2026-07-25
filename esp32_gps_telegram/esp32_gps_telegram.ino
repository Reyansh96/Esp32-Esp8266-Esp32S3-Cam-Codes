#include <WiFi.h>
#include <WiFiClientSecure.h>
#include <UniversalTelegramBot.h>
#include <ArduinoJson.h>
#include <TinyGPS++.h>
#include <HardwareSerial.h>
 
// WiFi credentials
const char* ssid = "TheSkywalker5g";
const char* password = "9708868689";
 
// Telegram bot token and chat ID
#define BOTtoken "Telegram bot token"
#define CHAT_ID "Telegram chat ID"
 
// Create WiFi and Telegram bot clients
WiFiClientSecure client;
UniversalTelegramBot bot(BOTtoken, client);
 
// GPS setup
HardwareSerial GPSSerial(1);
TinyGPSPlus gps;
 
// Bot request delay and timing
int botRequestDelay = 100;
unsigned long lastTimeBotRan;
 
void handleNewMessages(int numNewMessages) {
  Serial.println("Handling new messages");
  Serial.println(String(numNewMessages));
 
  for (int i = 0; i < numNewMessages; i++) {
    String chat_id = String(bot.messages[i].chat_id);
    if (chat_id != CHAT_ID) {
      bot.sendMessage(chat_id, "Unauthorized user", "");
      continue;
    }
 
    String text = bot.messages[i].text;
    Serial.println(text);
 
    String from_name = bot.messages[i].from_name;
    
    // Process GPS data
    while (GPSSerial.available()) {
      gps.encode(GPSSerial.read());
    }
    
    if (gps.charsProcessed() > 10) {
      float currentLat = gps.location.lat();
      float currentLng = gps.location.lng();
 
      if (text == "/start") {
        String welcomeMessage = "Welcome, " + from_name + ".\n";
        welcomeMessage += "Use the commands below to monitor the GPS location\n\n";
        welcomeMessage += "/location to get the current location\n";
        bot.sendMessage(chat_id, welcomeMessage, "");
      }
 
      if (text == "/location") {
        String locationMessage = "Location: https://www.google.com/maps/@" + String(currentLat, 6) + "," + String(currentLng, 6) + ",21z?entry=ttu";
        bot.sendMessage(chat_id, locationMessage, "");
      }
    }
  }
}
 
void setup() {
  Serial.begin(115200);
  GPSSerial.begin(9600, SERIAL_8N1, 16, 17);
 
  // Connect to WiFi
  WiFi.mode(WIFI_STA);
  WiFi.begin(ssid, password);
 
  #ifdef ESP32
    client.setCACert(TELEGRAM_CERTIFICATE_ROOT);
  #endif
 
  while (WiFi.status() != WL_CONNECTED) {
    delay(1000);
    Serial.println("Connecting to WiFi...");
  }
 
  // Print ESP32 local IP address
  Serial.println(WiFi.localIP());
}
 
void loop() {
  if (millis() > lastTimeBotRan + botRequestDelay) {
    int numNewMessages = bot.getUpdates(bot.last_message_received + 1);
 
    while (numNewMessages) {
      Serial.println("Got response");
      handleNewMessages(numNewMessages);
      numNewMessages = bot.getUpdates(bot.last_message_received + 1);
    }
 
    lastTimeBotRan = millis();
  }
}