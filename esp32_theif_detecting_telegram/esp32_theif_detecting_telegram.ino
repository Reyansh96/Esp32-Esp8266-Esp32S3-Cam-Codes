#include <WiFi.h>
#include <WiFiClientSecure.h>
#include <UniversalTelegramBot.h>
#include <ArduinoJson.h>

// Replace with your network credentials
const char* ssid = "Reyansh";
const char* password = "12345678";

// Initialize Telegram BOT
#define BOTtoken "your Bot Token"  // your Bot Token (Get from Botfather)

#define CHAT_ID "your_chat_id"

WiFiClientSecure client;
UniversalTelegramBot bot(BOTtoken, client);

int buzzer = 14;
const int motionSensor = 13; // PIR Motion Sensor
bool motionDetected = false;

// Indicates when motion is detected
void IRAM_ATTR detectsMovement() {
  Serial.println("THIEF DETECTED!!!");
  motionDetected = true;
}

void setup() {
  Serial.begin(115200);

  // PIR Motion Sensor mode INPUT_PULLUP
  pinMode(buzzer,OUTPUT);
  pinMode(motionSensor, INPUT_PULLUP);
  digitalWrite(buzzer,LOW);

  // Set motionSensor pin as interrupt, assign interrupt function and set RISING mode
  attachInterrupt(digitalPinToInterrupt(motionSensor), detectsMovement, RISING);

  // Attempt to connect to Wifi network:
  Serial.print("Connecting Wifi: ");
  Serial.println(ssid);

  WiFi.mode(WIFI_STA);
  WiFi.begin(ssid, password);
  client.setCACert(TELEGRAM_CERTIFICATE_ROOT); // Add root certificate for api.telegram.org
  
  while (WiFi.status() != WL_CONNECTED) {
    Serial.print(".");
    delay(500);
  }

  Serial.println("");
  Serial.println("WiFi connected");
  Serial.print("IP address: ");
  Serial.println(WiFi.localIP());

  bot.sendMessage(CHAT_ID, "Bot started up", "");
}

void loop() {
  if(motionDetected){
    bot.sendMessage(CHAT_ID, "THIEF DETECTED!!!", "");
    Serial.println("THIEF DETECTED!!!");
    digitalWrite(buzzer , HIGH);
    delay(600);
    digitalWrite(buzzer,LOW);
    delay(600);
    digitalWrite(buzzer , HIGH);
    delay(600);
    digitalWrite(buzzer,LOW);
    delay(600);
    digitalWrite(buzzer , HIGH);
    delay(600);
    digitalWrite(buzzer,LOW);
    delay(600);
    digitalWrite(buzzer , HIGH);
    delay(600);
    digitalWrite(buzzer,LOW);
    delay(600);
    digitalWrite(buzzer , HIGH);
    delay(600);
    digitalWrite(buzzer,LOW);
    delay(600);
    digitalWrite(buzzer , HIGH);
    delay(600);
    digitalWrite(buzzer,LOW);
    delay(600);
    digitalWrite(buzzer , HIGH);
    delay(600);
    digitalWrite(buzzer,LOW);
    delay(600);

    motionDetected = false;
  }
}