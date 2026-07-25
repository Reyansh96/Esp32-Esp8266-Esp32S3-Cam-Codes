#include <Arduino.h>
#include "ESP_I2S.h"
#include "FS.h"
#include "SD_MMC.h" // Swapped standard SD for high-speed SD_MMC

// --- I2S Microphone (INMP441) Pins ---
const uint8_t I2S_SCK = 41;
const uint8_t I2S_WS  = 42;
const uint8_t I2S_DIN = 2;

// --- Onboard SDMMC Card Pins ---
// These are the factory-wired default pins for integrated ESP32-S3 SD slots
const uint8_t SD_MMC_CLK = 39;
const uint8_t SD_MMC_CMD = 38;
const uint8_t SD_MMC_D0  = 40;

I2SClass i2s;

void setup() {
  Serial.begin(115200);
  delay(2000); 
  
  Serial.println("\n--- ESP32-S3 Audio Recorder Starting ---");

  // 1. Initialize the I2S Microphone
  Serial.println("Initializing INMP441 Microphone...");
  i2s.setPins(I2S_SCK, I2S_WS, -1, I2S_DIN); 
  
  if (!i2s.begin(I2S_MODE_STD, 16000, I2S_DATA_BIT_WIDTH_32BIT, I2S_SLOT_MODE_MONO, I2S_STD_SLOT_LEFT)) {
    Serial.println("[-] Failed to initialize I2S bus!");
    return;
  }
  Serial.println("[+] I2S initialized successfully.");

  // 2. Initialize the Onboard SD Card via SDMMC
  Serial.println("Initializing Onboard SD card (SDMMC Mode)...");
  
  // Configure the SDMMC pins
  if (!SD_MMC.setPins(SD_MMC_CLK, SD_MMC_CMD, SD_MMC_D0)) {
    Serial.println("[-] SDMMC Pin configuration failed!");
    return;
  }
  
  // Mount the card in 1-bit mode (the second argument 'true' specifies 1-bit mode)
  if (!SD_MMC.begin("/sdcard", true)) {
    Serial.println("[-] Failed to initialize SD card! Check if card is inserted & formatted FAT32.");
    return;
  }
  Serial.println("[+] SD Card mounted successfully via SDMMC.");

  // 3. Record Audio
  Serial.println("[!] Recording 5 seconds of audio... Speak into the mic!");
  size_t wav_size;
  uint8_t *wav_buffer = i2s.recordWAV(5, &wav_size); 

  if (wav_buffer == nullptr) {
    Serial.println("[-] Failed to allocate memory or record audio!");
    return;
  }
  Serial.println("[+] Recording complete. Processing file...");

  // 4. Save to MicroSD
  Serial.println("Writing to SD card as '/record.wav'...");
  File file = SD_MMC.open("/record.wav", FILE_WRITE);
  if (!file) {
    Serial.println("[-] Failed to open file for writing!");
    free(wav_buffer); 
    return;
  }

  if (file.write(wav_buffer, wav_size) != wav_size) {
    Serial.println("[-] File write error: Incomplete data written.");
  } else {
    Serial.println("[==== SUCCESS ====]");
    Serial.printf("Audio saved successfully! File size: %d bytes\n", wav_size);
  }
  
  file.close();
  free(wav_buffer); 
  Serial.println("System idle. Press RST button to record again.");
}

void loop() {
  // Keeping loop empty so it only records once per boot
}