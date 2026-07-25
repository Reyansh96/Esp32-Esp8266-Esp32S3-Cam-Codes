# ⚡ ESP32, ESP8266 & ESP32-S3 CAM Projects Library

[![Microcontroller](https://img.shields.io/badge/Hardware-ESP32%20%7C%20ESP32--S3%20%7C%20ESP8266-blue.svg)](https://www.espressif.com/)
[![Framework](https://img.shields.io/badge/Framework-Arduino%20C%2B%2B%20%7C%20Python-green.svg)](https://www.arduino.cc/)
[![AI Integration](https://img.shields.io/badge/AI-Gemini%20%7C%20NVIDIA%20NIM%20%7C%20OpenCV-orange.svg)](#-ai--vision-projects)
[![License](https://img.shields.io/badge/License-MIT-brightgreen.svg)](LICENSE)

A complete collection of embedded systems projects, IoT firmware, AI vision setups, and smart home experiments built for **ESP32**, **ESP8266**, **ESP32-S3**, and **ESP32-CAM** microcontrollers.

---

## 📌 Table of Contents

- [🧠 AI & Generative Vision](#-ai--generative-vision)
- [🎙️ Speech, Voice & Audio Processing](#️-speech-voice--audio-processing)
- [📸 Computer Vision & Camera Modules](#-computer-vision--camera-modules)
- [📡 IoT, Cloud & Instant Messaging](#-iot-cloud--instant-messaging)
- [🏎️ Robotics, Motors & ESP-NOW](#️-robotics-motors--esp-now)
- [📟 Displays, Sensors & Peripherals](#-displays-sensors--peripherals)
- [🛠️ Hardware Requirements](#️-hardware-requirements)
- [🚀 Getting Started](#-getting-started)
- [🔒 Security & Best Practices](#-security--best-practices)

---

## 🧠 AI & Generative Vision

Projects combining microcontrollers with cloud LLMs (Gemini AI, NVIDIA NIM) and on-device vision processing.

| Directory | Description |
| :--- | :--- |
| `esp32_cam_gemini_ai_photo_desc` | Captures images with ESP32-CAM and sends them to Gemini AI for image description. |
| `esp32_gemini_ai_response` | Direct integration with Google Gemini AI API on ESP32. |
| `esp32_gemini_ai_response_web` | Web dashboard for sending prompts and receiving Gemini AI responses. |
| `Nvidia_NIM_ESP32_cam` | Integrates NVIDIA NIM microservices with ESP32-CAM stream. |
| `esp32s3wroomNvidiaNIM` | Running NVIDIA NIM microservice requests from ESP32-S3 WROOM. |

---

## 🎙️ Speech, Voice & Audio Processing

Voice input, Speech-to-Text (STT), audio translation, and microphone processing using the INMP441 MEMS microphone module.

| Directory | Description |
| :--- | :--- |
| `ESP32_mic_INMP441` | Basic I2S audio recording setup for INMP441 microphone. |
| `esp32_INMP441_audio_Translation_Gemimi` | Captures audio with INMP441 and translates it via Gemini AI. |
| `esp32_voice_translation_inm441_oled` | Voice translation displaying real-time output on an SSD1306 OLED screen. |
| `esp32s3wroom_STT-gemini` | Speech-to-Text processing using ESP32-S3 and Gemini AI. |
| `esp32s3wroom_STT-NvidiaNIM_inmp441` | High-performance Speech-to-Text using ESP32-S3 + INMP441 + NVIDIA NIM. |

---

## 📸 Computer Vision & Camera Modules

Real-time object detection, face tracking, and color detection on ESP32-CAM and ESP32-S3 boards.

| Directory | Description |
| :--- | :--- |
| `CameraWebServer` | Standard ESP32-CAM web server for live video streaming. |
| `Esp32cam_Face_Tracking` | Pan/tilt tracking setup following detected faces. |
| `face_Detection_esp32` / `face_recognition_esp32` | Onboard face detection and recognition. |
| `OCV_ColourTrack_esp32cam` | Color tracking with OpenCV and ESP32-CAM. |
| `colour_detection_in_esp32S3` | Color sorting and tracking using ESP32-S3. |
| `objects_detection_esp32cam` | Real-time object detection using ESP32-CAM modules. |
| `QR_Code_ESP32_CAM` | Reads and decodes QR codes from the camera feed. |

---

## 📡 IoT, Cloud & Instant Messaging

Sending alerts, sensor data, and camera photos via Telegram, WhatsApp, and Email.

| Directory | Description |
| :--- | :--- |
| `esp32_whatsapp` / `esp32_temp_humid_whatsapp` | Send temperature/humidity alerts directly to WhatsApp. |
| `esp32_cam_telegram_photo` | Sends snapshot photos to a Telegram bot upon trigger. |
| `esp32_theif_detecting_telegram` | Intruder detection system that sends motion alerts to Telegram. |
| `esp32_gps_telegram` | Transmits real-time GPS location updates to a Telegram bot. |
| `esp32_email_messages` | Sends email notifications directly from ESP32 using SMTP. |

---

## 🏎️ Robotics, Motors & ESP-NOW

Low-latency wireless control, motor drivers, and RC vehicles using ESP-NOW, Bluetooth, and Wi-Fi.

| Directory | Description |
| :--- | :--- |
| `ESPNOW_Car_Transmitter` / `ESPNOW_Car_Receiver` | Peer-to-peer low-latency RC car control using ESP-NOW protocol. |
| `ESPNOW_DHT11_TRANSMITTER` / `ESPNOW_DHT11_RECIVER` | Wireless sensor node broadcasting data without Wi-Fi router. |
| `ESP32CAM_Car` / `wifi_car` | Mobile web-controlled robot car with live camera stream. |
| `AIR_MOUSE_ESP32_MPU6050` | Air mouse controller using MPU6050 gyroscope and Bluetooth HID. |
| `esp32_servo_slider_cont` | Web slider interface to adjust servo motor position. |

---

## 📟 Displays, Sensors & Peripherals

OLED screen interfaces, GPS modules, real-time clocks, and environmental sensors.

| Directory | Description |
| :--- | :--- |
| `esp32_oled_display` | SSD1306 0.96" OLED I2C integration and custom graphics drawing. |
| `Esp32_gps_oled_basic` | Displays latitude, longitude, and satellite status on OLED. |
| `real_time_clock_oled_esp32` | Digital clock displaying RTC time data on OLED screen. |
| `esp32_oled_joystick_game` | Mini retro game running on ESP32 with OLED and analog joystick. |
| `esp8266_dht11` | DHT11 temperature & humidity monitoring with ESP8266. |

---

## 🛠️ Hardware Requirements

Depending on the project directory you choose, you will need:

- **Development Boards:** ESP32-WROOM-32, ESP32-CAM (AI-Thinker), ESP32-S3-WROOM, ESP8266 (NodeMCU/Wemos D1 Mini).
- **Sensors & Modules:** INMP441 I2S Microphone, MPU6050 Accelerometer/Gyroscope, NEO-6M GPS, DHT11/DHT22, SSD1306 OLED (I2C).
- **Actuators:** SG90 / MG996R Servos, L298N / Motor Driver Shield.

---

## 🚀 Getting Started

1. **Clone the repository:**
   ```bash
   git clone [https://github.com/Reyansh96/Esp32-Esp8266-Esp32S3-Cam-Codes.git](https://github.com/Reyansh96/Esp32-Esp8266-Esp32S3-Cam-Codes.git)
