#include <WiFi.h>
#include <WebServer.h>

// SSID and password for the fake Wi-Fi
const char* ssid = "Reyrobo";  // Fake network name
const char* password = "12345678";       // Leave empty for open network

WebServer server(80); // Create a web server on port 80

void handleRoot() {
  server.send(200, "text/html", "<h1>Welcome to Free Wi-Fi</h1><p>This is a fake network for testing purposes.</p>");
}

void setup() {
  Serial.begin(115200);

  // Start the Access Point
  WiFi.softAP(ssid, password);
  Serial.println("Access Point started!");
  Serial.print("SSID: ");
  Serial.println(ssid);
  Serial.print("IP Address: ");
  Serial.println(WiFi.softAPIP());

  // Set up the web server
  server.on("/", handleRoot);
  server.begin();
  Serial.println("Web server started!");
}

void loop() {
  server.handleClient();
}
