#include <Arduino.h>
#include <WiFi.h>
#include <WiFiClientSecure.h>
#include "ESP_I2S.h"
#include "FS.h"
#include "SD_MMC.h"

// --- Configuration Credentials ---
const char* WIFI_SSID     = "Reyansh";
const char* WIFI_PASSWORD = "12345678";
const char* GEMINI_API_KEY = "YOUR_API_KEY"; // Replace with your Gemini API Key  
const char* GEMINI_MODEL   = "gemini-3-flash-preview"; 

// --- Onboard Pins Configuration ---
const uint8_t I2S_SCK = 41;
const uint8_t I2S_WS  = 42;
const uint8_t I2S_DIN = 2;

const uint8_t SD_MMC_CLK = 39;
const uint8_t SD_MMC_CMD = 38;
const uint8_t SD_MMC_D0  = 40;

I2SClass i2s;

// Forward Declarations
void runAudioPipeline();
void sendAudioToGemini();
void streamFileAsBase64(File &file, WiFiClientSecure &client);

void setup() {
  Serial.begin(115200);
  delay(2000);
  
  Serial.println("\n==============================================");
  Serial.println("--- ESP32-S3 Gemini STT Initializing ---");
  Serial.println("==============================================");

  // 1. Connect to Wi-Fi
  WiFi.begin(WIFI_SSID, WIFI_PASSWORD);
  Serial.print("Connecting to Wi-Fi");
  while (WiFi.status() != WL_CONNECTED) {
    delay(500);
    Serial.print(".");
  }
  Serial.println("\n[+] Wi-Fi Connected successfully!");

  // 2. Initialize Microphone
  i2s.setPins(I2S_SCK, I2S_WS, -1, I2S_DIN);
  if (!i2s.begin(I2S_MODE_STD, 16000, I2S_DATA_BIT_WIDTH_32BIT, I2S_SLOT_MODE_MONO, I2S_STD_SLOT_LEFT)) {
    Serial.println("[-] Failed to initialize I2S Microphone!");
    return;
  }
  Serial.println("[+] Microphone initialized.");

  // 3. Initialize SD Card
  if (!SD_MMC.setPins(SD_MMC_CLK, SD_MMC_CMD, SD_MMC_D0) || !SD_MMC.begin("/sdcard", true)) {
    Serial.println("[-] Failed to mount SD card!");
    return;
  }
  Serial.println("[+] SD Card mounted.");

  // Trigger our main audio processing loop once
  runAudioPipeline();
}

void loop() {
  // Keeping loop empty. Press the hardware RST button to record and process again!
}

void runAudioPipeline() {
  Serial.println("\n[!] Recording 5 seconds of audio... SPEAK NOW!");
  size_t wav_size;
  uint8_t *wav_buffer = i2s.recordWAV(5, &wav_size); 

  if (wav_buffer == nullptr) {
    Serial.println("[-] Recording failed: Memory allocation error.");
    return;
  }
  Serial.println("[+] Recording captured successfully.");

  // Save the audio file to SD Card
  File file = SD_MMC.open("/record.wav", FILE_WRITE);
  if (!file) {
    Serial.println("[-] Failed to open /record.wav for writing.");
    free(wav_buffer);
    return;
  }
  
  file.write(wav_buffer, wav_size);
  file.close();
  free(wav_buffer); // Instantly free up the big buffer to open memory space for Wi-Fi

  // Proceed to send the saved file to Gemini
  sendAudioToGemini();
}

void sendAudioToGemini() {
  File file = SD_MMC.open("/record.wav", FILE_READ);
  if (!file) {
    Serial.println("[-] Could not reopen /record.wav for reading.");
    return;
  }
  size_t wav_size = file.size();

  Serial.println("[+] Connecting to Google Gemini API servers...");
  WiFiClientSecure client;
  client.setInsecure(); // Bypasses root certificate checking for clean compilation

  if (!client.connect("generativelanguage.googleapis.com", 443)) {
    Serial.println("[-] Connection to Gemini API failed.");
    file.close();
    return;
  }

  // Define JSON wrapper strings
  String jsonHeader = "{\"contents\":[{\"parts\":[{\"text\":\"Provide an accurate text transcription of this audio file.\"},{\"inlineData\":{\"mimeType\":\"audio/wav\",\"data\":\"";
  String jsonFooter = "\"}}]}]}";

  // Compute exact content-length required by HTTP POST specification
  size_t base64_len = ((wav_size + 2) / 3) * 4;
  size_t total_content_length = jsonHeader.length() + base64_len + jsonFooter.length();

  // Send standard HTTP Headers
  client.print("POST /v1beta/models/");
  client.print(GEMINI_MODEL);
  client.print(":generateContent?key=");
  client.print(GEMINI_API_KEY);
  client.println(" HTTP/1.1");
  client.println("Host: generativelanguage.googleapis.com");
  client.println("Content-Type: application/json");
  client.print("Content-Length: ");
  client.println(total_content_length);
  client.println("Connection: close");
  client.println(); // Mandatory blank line between headers and body

  // Stream raw data out to the server chunk by chunk
  client.print(jsonHeader);
  streamFileAsBase64(file, client);
  client.print(jsonFooter);
  client.println();

  file.close();
  Serial.println("[+] Request transmitted. Awaiting transcription output...");

  // Capture the incoming server response
  while (client.connected()) {
    String line = client.readStringUntil('\n');
    if (line == "\r") break; // Skip the standard incoming HTTP Headers
  }

  String response = "";
  while (client.available()) {
    response += (char)client.read();
  }

  // Parse out text without external libraries by using simple string parsing
  int textPos = response.indexOf("\"text\": \"");
  if (textPos != -1) {
    int startPos = textPos + 9;
    int endPos = response.indexOf("\"", startPos);
    if (endPos != -1) {
      String transcript = response.substring(startPos, endPos);
      transcript.replace("\\n", "\n"); // Clean up raw escape formatting
      
      Serial.println("\n=====================================");
      Serial.println("[==== GEMINI AI STT TRANSCRIPT ====]");
      Serial.println(transcript);
      Serial.println("=====================================\n");
    }
  } else {
    Serial.println("[-] Raw server error or transcription failed. Server response:");
    Serial.println(response);
  }
  
  Serial.println("System idle. Press the ESP32 RST button to make another translation.");
}

// Low-memory inline Base64 streaming encoder 
void streamFileAsBase64(File &file, WiFiClientSecure &client) {
  const char b64_alphabet[] = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
  uint8_t in_buf[3];
  uint8_t out_buf[512]; // Buffer the output into 512-byte blocks for fast TCP writing
  int out_idx = 0;
  
  while (file.available()) {
    int bytes_read = file.read(in_buf, 3);
    if (bytes_read <= 0) break;
    
    out_buf[out_idx++] = b64_alphabet[in_buf[0] >> 2];
    if (bytes_read == 1) {
      out_buf[out_idx++] = b64_alphabet[(in_buf[0] & 0x03) << 4];
      out_buf[out_idx++] = '=';
      out_buf[out_idx++] = '=';
    } else if (bytes_read == 2) {
      out_buf[out_idx++] = b64_alphabet[((in_buf[0] & 0x03) << 4) | (in_buf[1] >> 4)];
      out_buf[out_idx++] = b64_alphabet[(in_buf[1] & 0x0F) << 2];
      out_buf[out_idx++] = '=';
    } else {
      out_buf[out_idx++] = b64_alphabet[((in_buf[0] & 0x03) << 4) | (in_buf[1] >> 4)];
      out_buf[out_idx++] = b64_alphabet[((in_buf[1] & 0x0F) << 2) | (in_buf[2] >> 6)];
      out_buf[out_idx++] = b64_alphabet[in_buf[2] & 0x3F];
    }
    
    if (out_idx >= 508 || !file.available()) {
      client.write(out_buf, out_idx);
      out_idx = 0;
    }
  }
}