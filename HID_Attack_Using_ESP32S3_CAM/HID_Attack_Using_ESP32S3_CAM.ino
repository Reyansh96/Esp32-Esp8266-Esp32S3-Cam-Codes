#include "USB.h"
#include "USBHIDKeyboard.h"

USBHIDKeyboard Keyboard;

void setup() {
  USB.begin();
  Keyboard.begin();

  delay(1000); // Minimal delay to ensure PC detects HID

  // Open Run dialog (Win + R)
  Keyboard.press(KEY_LEFT_GUI);
  Keyboard.press('r');
  delay(50);
  Keyboard.releaseAll();
  delay(300);

  // Type "chrome" and press Enter
  Keyboard.print("chrome");
  delay(50);
  Keyboard.write(KEY_RETURN);
  delay(1000); // Wait a moment for Chrome to open

  // Type the URL
  Keyboard.print("https://www.google.com");  // Replace with your URL
  delay(500);
  Keyboard.write(KEY_RETURN);
  delay(500);
  Keyboard.print("Raspberry pi 4 model b");
  Keyboard.write(KEY_RETURN);
}

void loop() {
  // Nothing needed here
}
