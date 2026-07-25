#include <Wire.h>
#include <MPU6050_light.h>
#include <BleMouse.h>

// ---------------- OBJECTS ----------------
MPU6050 mpu(Wire);
BleMouse bleMouse("ESP32 Tilt Mouse", "ESP32", 100);

// ---------------- PINS ----------------
#define SDA_PIN 21
#define SCL_PIN 22
#define CLICK_BTN 15

// ---------------- SETTINGS (SLOW & PRECISE) ----------------
float sensitivity = 0.45;
float deadZone = 5.7;
float smoothing = 0.99;
int maxStep = 9;
int updateRate = 30;

// ---------------- VARIABLES ----------------
float rollF = 0, pitchF = 0;
unsigned long lastUpdate = 0;

bool lastButtonState = HIGH;
unsigned long buttonPressTime = 0;
bool longPressHandled = false;

// ---------------- SETUP ----------------
void setup()
{
  Serial.begin(115200);

  pinMode(CLICK_BTN, INPUT_PULLUP);
  Wire.begin(SDA_PIN, SCL_PIN);

  Serial.println("Initializing MPU6050...");
  if (mpu.begin() != 0) {
    Serial.println("MPU6050 ERROR");
    while (1);
  }

  Serial.println("Keep device flat for calibration...");
  delay(1500);
  mpu.calcGyroOffsets();

  bleMouse.begin();
  Serial.println("BLE Mouse ready. Pair now.");
}

// ---------------- LOOP ----------------
void loop()
{
  mpu.update();

  float ax = mpu.getAccX();
  float ay = mpu.getAccY();
  float az = mpu.getAccZ();

  float roll  = atan2(ay, az) * 57.2958;
  float pitch = atan2(-ax, sqrt(ay * ay + az * az)) * 57.2958;

  rollF  = smoothing * rollF  + (1 - smoothing) * roll;
  pitchF = smoothing * pitchF + (1 - smoothing) * pitch;

  if (millis() - lastUpdate > updateRate && bleMouse.isConnected())
  {
    lastUpdate = millis();

    int dx = angleToMouse(rollF);
    int dy = -angleToMouse(pitchF);

    if (dx != 0 || dy != 0)
    {
      bleMouse.move(dx, dy);
    }

    // -------- BUTTON CLICK LOGIC --------
    bool buttonState = digitalRead(CLICK_BTN);

    // Button pressed
    if (buttonState == LOW && lastButtonState == HIGH)
    {
      buttonPressTime = millis();
      longPressHandled = false;
    }

    // Button held (LONG PRESS)
    if (buttonState == LOW && !longPressHandled &&
        millis() - buttonPressTime >= 500)
    {
      bleMouse.click(MOUSE_RIGHT);   // RIGHT CLICK
      longPressHandled = true;
    }

    // Button released (SHORT PRESS)
    if (buttonState == HIGH && lastButtonState == LOW)
    {
      if (!longPressHandled)
      {
        bleMouse.click(MOUSE_LEFT);  // LEFT CLICK
      }
    }

    lastButtonState = buttonState;
  }
}

// ---------------- FUNCTIONS ----------------
int angleToMouse(float angle)
{
  if (abs(angle) < deadZone) return 0;

  float move = (abs(angle) - deadZone) * sensitivity;
  move = constrain(move, 0, maxStep);

  return (angle > 0) ? move : -move;
}
