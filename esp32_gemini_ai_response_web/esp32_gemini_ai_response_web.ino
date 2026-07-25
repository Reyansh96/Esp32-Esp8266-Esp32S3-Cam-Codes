#include <WiFi.h>
#include <WebServer.h>
#include <HTTPClient.h>
#include <ArduinoJson.h>

// ==== Wi-Fi Credentials ====
const char* ssid = "iPhone";     // Your WiFi SSID
const char* password = "12345678";  // Your WiFi Password

// ==== Gemini API ====
const char* API_KEY = "YOUR_API_KEY";
const char* MAX_TOKENS = "10000";

// Create Web Server on Port 80
WebServer server(80);

// ==== HTML Page for Browser ====
String HTML_PAGE(String response = "") {
  String page = R"rawliteral(
    <!DOCTYPE html>
    <html>
    <head>
      <title>ReyBot AI Chat</title>
      <style>
        body {
          font-family: Arial, sans-serif;
          background: #f4f4f4;
          text-align: center;
          padding: 20px;
        }
        h1 { color: #333; }
        form { margin: 20px auto; max-width: 400px; }
        input[type=text] {
          width: 90%;
          padding: 10px;
          font-size: 16px;
        }
        input[type=submit] {
          padding: 10px 20px;
          font-size: 16px;
          background: #007bff;
          color: white;
          border: none;
          cursor: pointer;
        }
        .response-box {
          margin-top: 20px;
          padding: 10px;
          background: #fff;
          border: 1px solid #ddd;
          border-radius: 5px;
          text-align: left;
          white-space: pre-wrap;
        }
      </style>
    </head>
    <body>
      <h1>ReyBot AI Chat</h1>
      <form action="/get" method="GET">
        <input type="text" name="prompt" placeholder="Type your message..." required>
        <br><br>
        <input type="submit" value="Ask Gemini">
      </form>
  )rawliteral";

  if (response != "") {
    page += "<div class='response-box'><strong>Response:</strong><br>" + response + "</div>";
  }

  page += R"rawliteral(
    </body>
    </html>
  )rawliteral";

  return page;
}

// ==== Initialize WiFi ====
void initWiFi() {
  WiFi.mode(WIFI_STA);
  WiFi.begin(ssid, password);
  Serial.print("Connecting to WiFi ..");
  while (WiFi.status() != WL_CONNECTED) {
    Serial.print('.');
    delay(1000);
  }
  Serial.println("\nConnected to WiFi!");
  Serial.print("ESP32 Web Server IP Address: ");
  Serial.println(WiFi.localIP());
}

// ==== Fetch Response from Gemini API ====
String getGeminiResponse(String user_prompt) {
  HTTPClient https;
  String response = "";

  String endpoint = "https://generativelanguage.googleapis.com/v1beta/models/gemini-1.5-flash:generateContent?key=" + String(API_KEY);

  if (https.begin(endpoint)) {
    https.addHeader("Content-Type", "application/json");

    // Create JSON payload
    String payload = "{\"contents\": [{\"parts\":[{\"text\":\"" + user_prompt + "\"}]}],"
                     "\"generationConfig\": {\"maxOutputTokens\": " + String(MAX_TOKENS) + "}}";

    // Send POST request
    int httpCode = https.POST(payload);

    if (httpCode == HTTP_CODE_OK) {
      String resPayload = https.getString();
      Serial.println("Gemini API Raw Response:");
      Serial.println(resPayload);

      // Parse JSON
      DynamicJsonDocument doc(2048);
      DeserializationError error = deserializeJson(doc, resPayload);
      if (!error) {
        response = doc["candidates"][0]["content"]["parts"][0]["text"].as<String>();
      } else {
        response = "Error parsing JSON response.";
      }
    } else {
      response = "HTTP Request failed. Code: " + String(httpCode);
    }
    https.end();
  } else {
    response = "Connection to Gemini API failed!";
  }

  return response;
}

// ==== Web Server Handlers ====
void handleRoot() {
  server.send(200, "text/html", HTML_PAGE());
}

void handleGetPrompt() {
  if (server.hasArg("prompt")) {
    String user_prompt = server.arg("prompt");
    Serial.println("User Prompt: " + user_prompt);

    String ai_response = getGeminiResponse(user_prompt);
    server.send(200, "text/html", HTML_PAGE(ai_response));
  } else {
    server.send(400, "text/plain", "Bad Request: No prompt provided");
  }
}

// ==== Setup ====
void setup() {
  Serial.begin(115200);
  initWiFi();

  // Configure Web Server Routes
  server.on("/", handleRoot);
  server.on("/get", handleGetPrompt);

  server.begin();
  Serial.println("Web server started!");
}

// ==== Main Loop ====
void loop() {
  server.handleClient();
}
