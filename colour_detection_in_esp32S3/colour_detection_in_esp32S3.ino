#include "esp_camera.h"
#include "Arduino.h"
#include <Adafruit_NeoPixel.h>

#define LED_PIN 21  // Internal RGB LED (WS2812) on GPIO21
#define NUM_PIXELS 1 // Only one internal LED

Adafruit_NeoPixel pixel(NUM_PIXELS, LED_PIN, NEO_GRB + NEO_KHZ800);

// XIAO ESP32S3 Sense Camera Pin Configuration
#define PWDN_GPIO_NUM     -1
#define RESET_GPIO_NUM    -1
#define XCLK_GPIO_NUM      10
#define SIOD_GPIO_NUM      40
#define SIOC_GPIO_NUM      39

#define Y9_GPIO_NUM       48
#define Y8_GPIO_NUM       11
#define Y7_GPIO_NUM       12
#define Y6_GPIO_NUM       14
#define Y5_GPIO_NUM       16
#define Y4_GPIO_NUM       18
#define Y3_GPIO_NUM       17
#define Y2_GPIO_NUM       15
#define VSYNC_GPIO_NUM    38
#define HREF_GPIO_NUM     47
#define PCLK_GPIO_NUM     13

void setup() {
  Serial.begin(115200);

  // Initialize WS2812 internal LED
  pixel.begin();
  pixel.clear();
  pixel.show(); // Turn off LED initially

  // Camera Configuration
  camera_config_t config;
  config.ledc_channel = LEDC_CHANNEL_0;
  config.ledc_timer = LEDC_TIMER_0;
  config.pin_d0 = Y2_GPIO_NUM;
  config.pin_d1 = Y3_GPIO_NUM;
  config.pin_d2 = Y4_GPIO_NUM;
  config.pin_d3 = Y5_GPIO_NUM;
  config.pin_d4 = Y6_GPIO_NUM;
  config.pin_d5 = Y7_GPIO_NUM;
  config.pin_d6 = Y8_GPIO_NUM;
  config.pin_d7 = Y9_GPIO_NUM;
  config.pin_xclk = XCLK_GPIO_NUM;
  config.pin_pclk = PCLK_GPIO_NUM;
  config.pin_vsync = VSYNC_GPIO_NUM;
  config.pin_href = HREF_GPIO_NUM;
  config.pin_sscb_sda = SIOD_GPIO_NUM;
  config.pin_sscb_scl = SIOC_GPIO_NUM;
  config.pin_pwdn = PWDN_GPIO_NUM;
  config.pin_reset = RESET_GPIO_NUM;
  config.xclk_freq_hz = 20000000;
  config.pixel_format = PIXFORMAT_RGB565; // RGB Format

  // Frame buffer settings
  config.frame_size = FRAMESIZE_QVGA;  // 320x240 resolution
  config.jpeg_quality = 10;
  config.fb_count = 1;

  // Initialize Camera
  if (esp_camera_init(&config) != ESP_OK) {
    Serial.println("Camera initialization failed!");
    return;
  }
  Serial.println("Camera initialized successfully!");
}

void loop() {
  // Capture image
  camera_fb_t *fb = esp_camera_fb_get();
  if (!fb) {
    Serial.println("Camera capture failed");
    return;
  }

  // Variables to count blue pixels
  int blue_pixels = 0;
  int total_pixels = 0;

  for (int i = 0; i < fb->len; i += 2) {
    uint16_t pixel = fb->buf[i] | (fb->buf[i + 1] << 8); // RGB565 format
    int r = ((pixel >> 11) & 0x1F) * 8; // Extract Red component
    int g = ((pixel >> 5) & 0x3F) * 4;  // Extract Green component
    int b = (pixel & 0x1F) * 8;        // Extract Blue component

    // Condition for detecting blue color
    if (b > 120 && b > r * 1.5 && b > g * 1.5) { 
      blue_pixels++;
    }

    total_pixels++;
  }

  // Calculate blue percentage
  float blue_ratio = (float)blue_pixels / total_pixels * 100.0;

  // Threshold for detecting blue color
  if (blue_ratio > 10.0) {  // Adjust threshold as needed
    Serial.println("Blue color detected! Turning LED ON.");
    pixel.setPixelColor(0, pixel.Color(0, 0, 255)); // Set internal LED to blue
    pixel.show();
  } else {
    Serial.println("No significant blue detected. Turning LED OFF.");
    pixel.clear();
    pixel.show();
  }

  // Release frame buffer
  esp_camera_fb_return(fb);

  delay(2000); // Wait before next capture
}
