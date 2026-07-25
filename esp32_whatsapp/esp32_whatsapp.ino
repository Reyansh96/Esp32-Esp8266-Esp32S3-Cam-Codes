//Tech Trends Shameer

#include <WiFi.h>
#include <ThingESP.h>

ThingESP32 thing("Reyansh", "ControlLEDEsp32", "LED1234");

int LIGHT = 13;

unsigned long previousMillis = 0;
const long INTERVAL = 6000;  

void setup()
{
  Serial.begin(115200);
  pinMode(LIGHT, OUTPUT);
  thing.SetWiFi("THE_ROBOTRONICS_CLUB_5G","WROindia2021");
  thing.initDevice();
}

String HandleResponse(String query)
{
  if (query == "light on") {
    digitalWrite(LIGHT, 1);
    return "Done: Light Turned ON";
  }

  else if (query == "light off") {
    digitalWrite(LIGHT, 0);
    return "Done: Light Turned OFF";
  }

  else if (query == "light status")
    return digitalRead(LIGHT) ? "LIGHT is ON" : "LIGHT is OFF";
  else return "Your query was invalid..";

}


void loop()
{
  thing.Handle();

}
