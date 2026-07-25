// ESP32 + SSD1306 (128x64) - "Samsung S25 Ultra" stylized mockup
#include <Wire.h>
#include <Adafruit_GFX.h>
#include <Adafruit_SSD1306.h>

#define SCREEN_WIDTH 128
#define SCREEN_HEIGHT 64

Adafruit_SSD1306 display(SCREEN_WIDTH, SCREEN_HEIGHT, &Wire, -1);

void drawPhone(int cx, int cy, int w, int h) {
  int left = cx - w/2;
  int top  = cy - h/2;
  int radius = 6;

  // Outer phone frame (rounded)
  display.fillRoundRect(left, top, w, h, radius, SSD1306_WHITE);
  // Inner bezel (simulate glass area) - slightly smaller and inverted color
  display.fillRoundRect(left+2, top+2, w-4, h-4, radius-1, SSD1306_BLACK);
  display.drawRoundRect(left+2, top+2, w-4, h-4, radius-1, SSD1306_WHITE);

  // Camera bump (top-left area) - rectangle with rounded corners
  int bumpW = 26;
  int bumpH = 14;
  int bumpX = left + 8;
  int bumpY = top + 6;
  display.fillRoundRect(bumpX, bumpY, bumpW, bumpH, 3, SSD1306_WHITE);
  display.drawRoundRect(bumpX+1, bumpY+1, bumpW-2, bumpH-2, 3, SSD1306_BLACK);

  // Camera lenses inside bump (3 lenses + periscope & flash)
  int lensY = bumpY + bumpH/2;
  // Left column: large periscope lens
  display.fillCircle(bumpX + 5, lensY, 3, SSD1306_BLACK);
  display.drawCircle(bumpX + 5, lensY, 3, SSD1306_WHITE);
  // Middle: two stacked lenses
  display.fillCircle(bumpX + 12, bumpY + 4, 2, SSD1306_BLACK);
  display.drawCircle(bumpX + 12, bumpY + 4, 2, SSD1306_WHITE);
  display.fillCircle(bumpX + 12, bumpY + 10, 2, SSD1306_BLACK);
  display.drawCircle(bumpX + 12, bumpY + 10, 2, SSD1306_WHITE);
  // Right small lens and LED
  display.fillCircle(bumpX + 20, lensY - 2, 2, SSD1306_BLACK);
  display.drawCircle(bumpX + 20, lensY - 2, 2, SSD1306_WHITE);
  // Flash (tiny rectangle)
  display.fillRect(bumpX + 18, bumpY + bumpH - 4, 4, 2, SSD1306_WHITE);

  // Front camera punch-hole (top center)
  int holeX = cx + w/6;
  int holeY = top + 6;
  display.fillCircle(holeX, holeY, 1, SSD1306_WHITE); // simulate tiny sensor highlight
  display.fillCircle(holeX, holeY, 0, SSD1306_BLACK);

  // Screen area inside bezel
  int screenLeft = left + 8;
  int screenTop  = top + 22;
  int screenW    = w - 16;
  int screenH    = h - 28;
  display.fillRect(screenLeft, screenTop, screenW, screenH, SSD1306_WHITE);
  display.fillRect(screenLeft+1, screenTop+1, screenW-2, screenH-2, SSD1306_BLACK);

  // Status bar (time, network icons) at top of screen
  display.setTextSize(1);
  display.setTextColor(SSD1306_WHITE);
  display.setCursor(screenLeft + 4, screenTop + 2);
  display.print("10:24"); // example time
  // Network bars (right)
  int nbX = screenLeft + screenW - 18;
  for (int i = 0; i < 3; i++) {
    display.drawRect(nbX + i*4, screenTop + 3 + (2-i), 3, 3 + i, SSD1306_WHITE);
  }
  // Battery symbol
  display.drawRect(screenLeft + screenW - 6, screenTop + 4, 4, 6, SSD1306_WHITE);
  display.drawRect(screenLeft + screenW - 2, screenTop + 6, 1, 2, SSD1306_WHITE);
  display.fillRect(screenLeft + screenW - 6 + 1, screenTop + 5, 2, 4, SSD1306_WHITE);

  // Big clock and weather widget
  display.setTextSize(1);
  display.setCursor(screenLeft + 6, screenTop + 12);
  display.print("Wednesday");
  display.setTextSize(2);
  display.setCursor(screenLeft + 6, screenTop + 22);
  display.print("10:24");

  // App icons grid (3x2) - small rounded squares with symbols
  int iconSize = 10;
  int gap = 6;
  int startX = screenLeft + 6;
  int startY = screenTop + screenH - (iconSize*2 + gap*2) - 6;
  for (int row = 0; row < 2; row++) {
    for (int col = 0; col < 3; col++) {
      int ix = startX + col * (iconSize + gap);
      int iy = startY + row * (iconSize + gap);
      display.drawRoundRect(ix, iy, iconSize, iconSize, 2, SSD1306_WHITE);
      // place simple symbol inside each icon
      int cxIcon = ix + iconSize/2;
      int cyIcon = iy + iconSize/2;
      if ((row*3 + col) % 3 == 0) {
        display.drawLine(cxIcon-2, cyIcon, cxIcon+2, cyIcon, SSD1306_WHITE); // dash
      } else if ((row*3 + col) % 3 == 1) {
        display.fillCircle(cxIcon, cyIcon-1, 1, SSD1306_WHITE); // dot
      } else {
        display.drawCircle(cxIcon, cyIcon-1, 2, SSD1306_WHITE); // ring
      }
    }
  }

  // Navigation pill (bottom center)
  int pillW = 24;
  int pillH = 4;
  int pillX = cx - pillW/2;
  int pillY = screenTop + screenH - 6;
  display.fillRoundRect(pillX, pillY, pillW, pillH, 3, SSD1306_WHITE);
  display.fillRoundRect(pillX+1, pillY+1, pillW-2, pillH-2, 3, SSD1306_BLACK);

  // Brand "SAMSUNG" small label on phone back (simulate on lower bezel)
  display.setTextSize(1);
  display.setCursor(cx - 18, top + h - 12);
  display.print("SAMSUNG");
}

void setup() {
  Wire.begin();
  if (!display.begin(SSD1306_SWITCHCAPVCC, 0x3C)) {
    // try alternate address if needed
    if (!display.begin(SSD1306_SWITCHCAPVCC, 0x3D)) {
      Serial.begin(115200);
      Serial.println(F("SSD1306 allocation failed"));
      for (;;);
    }
  }

  display.clearDisplay();
  // Draw background (bring out the phone)
  display.fillRect(0, 0, SCREEN_WIDTH, SCREEN_HEIGHT, SSD1306_BLACK);

  // Draw a subtle phone shadow
  for (int s = 0; s < 3; s++) {
    display.drawRoundRect(18 - s, 4 - s, 92 + s*2, 56 + s*2, 8 + s, SSD1306_WHITE);
  }

  drawPhone(64, 32, 84, 56); // center phone on the screen

  display.display();
}

void loop() {
  // no animation by default; keep display static
  delay(1000);
}
