#include <Arduino.h>
#include <WiFi.h>
#include <WiFiClientSecure.h>
#include "ESP_I2S.h"
#include "FS.h"
#include "SD_MMC.h"
#include <ArduinoJson.h>

// --- Wi-Fi & API Configuration ---
const char* ssid     = "Reyansh";
const char* password = "12345678";
const char* apiKey   = "YOUR_API_KEY"; 

// NVIDIA NIM API Details
const char* server = "integrate.api.nvidia.com";
const int port = 443;

// --- I2S Microphone (INMP441) Pins ---
const uint8_t I2S_SCK = 41;
const uint8_t I2S_WS  = 42;
const uint8_t I2S_DIN = 2;

// --- Onboard SDMMC Card Pins ---
const uint8_t SD_MMC_CLK = 39;
const uint8_t SD_MMC_CMD = 38;
const uint8_t SD_MMC_D0  = 40;

const char* filename = "/record.wav"; 

I2SClass i2s;

// --- Function Prototypes ---
bool recordAudioToSD();
void connectWiFi();
void transcribeAudio();

void setup() {
    Serial.begin(115200);
    delay(2000); 
    
    Serial.println("\n--- ESP32-S3 Audio Record & Transcribe Pipeline ---");

    // 1. Initialize the Onboard SD Card via SDMMC
    Serial.println("\n[1/4] Initializing Onboard SD card (SDMMC Mode)...");
    if (!SD_MMC.setPins(SD_MMC_CLK, SD_MMC_CMD, SD_MMC_D0)) {
        Serial.println("[-] SDMMC Pin configuration failed!");
        while (true) delay(1000);
    }
    
    if (!SD_MMC.begin("/sdcard", true)) {
        Serial.println("[-] Failed to initialize SD card! Check insertion & FAT32 format.");
        while (true) delay(1000);
    }
    Serial.println("[+] SD Card mounted successfully.");

    // 2. Initialize Microphone & Record
    // Note: We do this before WiFi to ensure maximum free heap memory is available for the audio buffer.
    Serial.println("\n[2/4] Setting up I2S Microphone...");
    i2s.setPins(I2S_SCK, I2S_WS, -1, I2S_DIN); 
    
    if (!i2s.begin(I2S_MODE_STD, 16000, I2S_DATA_BIT_WIDTH_32BIT, I2S_SLOT_MODE_MONO, I2S_STD_SLOT_LEFT)) {
        Serial.println("[-] Failed to initialize I2S bus!");
        while (true) delay(1000);
    }
    
    if (recordAudioToSD()) {
        // 3. Connect to Wi-Fi now that recording RAM is freed
        Serial.println("\n[3/4] Initializing Network...");
        connectWiFi();

        // 4. Process transcription
        Serial.println("\n[4/4] Starting Cloud Transcription...");
        transcribeAudio();
    } else {
        Serial.println("\n[-] Recording failed, skipping transcription.");
    }
    
    Serial.println("\nSystem idle. Press RST button to run pipeline again.");
}

void loop() {
    // Left empty so it only runs once per boot
}

bool recordAudioToSD() {
    Serial.println("[!] Recording 5 seconds of audio... Speak into the mic!");
    size_t wav_size;
    
    // Allocate buffer and record
    uint8_t *wav_buffer = i2s.recordWAV(5, &wav_size); 

    if (wav_buffer == nullptr) {
        Serial.println("[-] Failed to allocate memory or record audio! (Heap may be fragmented)");
        return false;
    }
    Serial.println("[+] Recording complete. Saving to SD...");

    File file = SD_MMC.open(filename, FILE_WRITE);
    if (!file) {
        Serial.println("[-] Failed to open file for writing on SD card!");
        free(wav_buffer); 
        return false;
    }

    if (file.write(wav_buffer, wav_size) != wav_size) {
        Serial.println("[-] File write error: Incomplete data written.");
        file.close();
        free(wav_buffer);
        return false;
    } 

    Serial.printf("[+] Audio saved successfully! File size: %d bytes\n", wav_size);
    
    file.close();
    free(wav_buffer); // Crucial: Free the large block of RAM before opening WiFi
    return true;
}

void connectWiFi() {
    WiFi.begin(ssid, password);
    Serial.print("Connecting to Wi-Fi");
    while (WiFi.status() != WL_CONNECTED) {
        delay(500);
        Serial.print(".");
    }
    Serial.println("\n[+] Connected to Wi-Fi network!");
}

void transcribeAudio() {
    File audioFile = SD_MMC.open(filename, FILE_READ);
    if (!audioFile) {
        Serial.printf("[-] Error: Could not open file %s from SD card.\n", filename);
        return;
    }
    
    size_t fileSize = audioFile.size();
    Serial.printf("[+] Successfully opened file: %s (%d bytes)\n", filename, fileSize);

    // Calculate Content-Length
    size_t base64Size = ((fileSize + 2) / 3) * 4;
    
    String jsonHead = "{\"model\": \"nvidia/nemotron-3-nano-omni-30b-a3b-reasoning\", \"messages\": [{\"role\": \"user\", \"content\": [{\"type\": \"text\", \"text\": \"Please provide an accurate text transcription of this audio file and give me the answer to the question\"}, {\"type\": \"audio_url\", \"audio_url\": {\"url\": \"data:audio/wav;base64,";
    String jsonTail = "\"}}]}]}";
    
    size_t totalContentLength = jsonHead.length() + base64Size + jsonTail.length();

    WiFiClientSecure client;
    client.setInsecure(); 
    client.setTimeout(30000); // 30-second network read allowance timeout

    Serial.println("Connecting to NVIDIA NIM API cloud server...");
    if (!client.connect(server, port)) {
        Serial.println("[-] Connection to NVIDIA server failed!");
        audioFile.close();
        return;
    }

    // Send HTTP POST Request Headers
    client.println("POST /v1/chat/completions HTTP/1.1");
    client.print("Host: "); client.println(server);
    client.print("Authorization: Bearer "); client.println(apiKey);
    client.println("Content-Type: application/json");
    client.print("Content-Length: "); client.println(totalContentLength);
    client.println("Connection: close");
    client.println(); 

    // Stream out the JSON Opening Structure
    client.print(jsonHead);

    // Stream out Base64 data chunks
    Serial.println("[+] Streaming audio data safely via block-by-block Base64 converter...");
    const char base64_chars[] = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
    uint8_t input_buf[3];
    char chunk_buf[1200]; 
    int chunk_idx = 0;

    while (audioFile.available()) {
        int num_read = audioFile.read(input_buf, 3);
        if (num_read == 0) break;

        chunk_buf[chunk_idx++] = base64_chars[input_buf[0] >> 2];
        chunk_buf[chunk_idx++] = base64_chars[((input_buf[0] & 0x03) << 4) | ((num_read > 1 ? input_buf[1] : 0) >> 4)];
        chunk_buf[chunk_idx++] = (num_read > 1) ? base64_chars[((input_buf[1] & 0x0F) << 2) | ((num_read > 2 ? input_buf[2] : 0) >> 6)] : '=';
        chunk_buf[chunk_idx++] = (num_read > 2) ? base64_chars[input_buf[2] & 0x3F] : '=';

        if (chunk_idx >= 1200) {
            client.write((uint8_t*)chunk_buf, chunk_idx);
            chunk_idx = 0;
            yield(); 
        }
    }
    
    if (chunk_idx > 0) {
        client.write((uint8_t*)chunk_buf, chunk_idx);
    }
    audioFile.close(); 

    client.print(jsonTail);
    client.flush();
    Serial.println("[+] Data transmission finished. Awaiting response status...");

    // 1. Read and inspect the primary HTTP Status Line
    String statusLine = client.readStringUntil('\n');
    Serial.print("\n[Server Response Line]: ");
    Serial.println(statusLine);

    // 2. Clear out the remaining response headers and capture transfer properties
    bool isChunked = false;
    long contentLength = -1;

    while (client.connected()) {
        String line = client.readStringUntil('\n');
        if (line == "\r") {
            break; 
        }
        if (line.indexOf("Transfer-Encoding: chunked") != -1 || line.indexOf("transfer-encoding: chunked") != -1) {
            isChunked = true;
        }
        if (line.indexOf("Content-Length:") != -1 || line.indexOf("content-length:") != -1) {
            int colonIdx = line.indexOf(":");
            contentLength = line.substring(colonIdx + 1).toInt();
        }
    }

    // 3. Read the HTTP response body safely into a local continuous String buffer
    String responseBody = "";
    responseBody.reserve(4096); 

    if (isChunked) {
        while (client.connected()) {
            String hexSize = client.readStringUntil('\n');
            hexSize.trim();
            if (hexSize.length() == 0) continue;
            
            long chunkSize = strtol(hexSize.c_str(), NULL, 16);
            if (chunkSize == 0) break; // Trailing terminator chunk found
            
            long bytesRead = 0;
            unsigned long startMs = millis();
            while (bytesRead < chunkSize && (millis() - startMs < 15000)) {
                while (client.available() && bytesRead < chunkSize) {
                    responseBody += (char)client.read();
                    bytesRead++;
                }
                if (bytesRead < chunkSize) delay(10);
            }
            client.readStringUntil('\n'); // Consume the chunk trailing \r\n
        }
    } else if (contentLength > 0) {
        unsigned long startMs = millis();
        while (responseBody.length() < contentLength && (millis() - startMs < 15000)) {
            while (client.available() && responseBody.length() < contentLength) {
                responseBody += (char)client.read();
            }
            if (responseBody.length() < contentLength) delay(10);
        }
    } else {
        unsigned long lastDataMs = millis();
        while (client.connected() || client.available()) {
            if (client.available()) {
                responseBody += (char)client.read();
                lastDataMs = millis();
            } else {
                if (millis() - lastDataMs > 4000) break;
                delay(10);
            }
        }
    }

    if (statusLine.indexOf("200") == -1) {
        Serial.println("[-] Server returned an error HTTP status code! Halting execution.");
        Serial.println(responseBody);
        client.stop();
        return;
    }

    // 4. Safely parse the complete string from local RAM
    Serial.println("\n[+] Parsing transcription data...");
    JsonDocument doc;
    DeserializationError error = deserializeJson(doc, responseBody);

    if (error) {
        Serial.print("[-] JSON response parsing failed: ");
        Serial.println(error.c_str());
        client.stop();
        return;
    }

    // Extract fields out of the OpenAI-compliant layout
    const char* reasoning = doc["choices"][0]["message"]["reasoning"];
    const char* content   = doc["choices"][0]["message"]["content"];

    if (reasoning) {
        Serial.println("\n================= MODEL REASONING TRACE =================");
        Serial.println(reasoning);
    }

    if (content) {
        Serial.println("\n=================== FINAL TRANSCRIPTION ===================");
        Serial.println(content);
        Serial.println("===========================================================");
    } else {
        Serial.println("[-] Error finding content keys in target JSON layout structure.");
    }

    client.stop();
}