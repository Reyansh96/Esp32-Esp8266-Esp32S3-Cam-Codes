#include <Wire.h>
#include <Adafruit_GFX.h>
#include <Adafruit_SSD1306.h>

#define SCREEN_WIDTH 128
#define SCREEN_HEIGHT 64
Adafruit_SSD1306 display(SCREEN_WIDTH, SCREEN_HEIGHT, &Wire, -1);

// --- Joystick pins ---
#define JOY_X 35
#define JOY_Y 34
#define JOY_SW 32

// --- Game constants ---
#define BOX_SIZE 4
#define MAX_LENGTH 100
#define DELAY_TIME 80

int snakeX[MAX_LENGTH];
int snakeY[MAX_LENGTH];
int snakeLength = 3;

int foodX, foodY;
int dirX = 1, dirY = 0; // start moving right
bool gameOver = false;

void setup() {
  Serial.begin(115200);
  pinMode(JOY_SW, INPUT_PULLUP);

  Wire.begin();
  if (!display.begin(SSD1306_SWITCHCAPVCC, 0x3C)) {
    Serial.println("OLED not found!");
    for (;;);
  }
  randomSeed(analogRead(0));
  display.clearDisplay();
  display.display();

  // Initialize snake position
  for (int i = 0; i < snakeLength; i++) {
    snakeX[i] = 20 - i * BOX_SIZE;
    snakeY[i] = 20;
  }

  spawnFood();
}

void loop() {
  if (!gameOver) {
    readJoystick();
    moveSnake();
    checkCollision();
    drawGame();
    delay(DELAY_TIME);
  } else {
    showGameOver();
  }
}

void readJoystick() {
  int xVal = analogRead(JOY_X);
  int yVal = analogRead(JOY_Y);
  bool button = digitalRead(JOY_SW) == LOW;

  if (xVal < 1000 && dirX == 0) { // left
    dirX = -1; dirY = 0;
  } else if (xVal > 3000 && dirX == 0) { // right
    dirX = 1; dirY = 0;
  } else if (yVal < 1000 && dirY == 0) { // up
    dirX = 0; dirY = -1;
  } else if (yVal > 3000 && dirY == 0) { // down
    dirX = 0; dirY = 1;
  }

  if (button) { // restart if pressed
    resetGame();
  }
}

void moveSnake() {
  // Move body
  for (int i = snakeLength - 1; i > 0; i--) {
    snakeX[i] = snakeX[i - 1];
    snakeY[i] = snakeY[i - 1];
  }

  // Move head
  snakeX[0] += dirX * BOX_SIZE;
  snakeY[0] += dirY * BOX_SIZE;

  // Eat food
  if (snakeX[0] == foodX && snakeY[0] == foodY) {
    if (snakeLength < MAX_LENGTH) snakeLength++;
    spawnFood();
  }
}

void spawnFood() {
  foodX = (random(0, SCREEN_WIDTH / BOX_SIZE)) * BOX_SIZE;
  foodY = (random(0, SCREEN_HEIGHT / BOX_SIZE)) * BOX_SIZE;
}

void checkCollision() {
  // Wall collision
  if (snakeX[0] < 0 || snakeX[0] >= SCREEN_WIDTH || snakeY[0] < 0 || snakeY[0] >= SCREEN_HEIGHT) {
    gameOver = true;
  }

  // Self collision
  for (int i = 1; i < snakeLength; i++) {
    if (snakeX[0] == snakeX[i] && snakeY[0] == snakeY[i]) {
      gameOver = true;
      break;
    }
  }
}

void drawGame() {
  display.clearDisplay();

  // Draw food
  display.fillRect(foodX, foodY, BOX_SIZE, BOX_SIZE, SSD1306_WHITE);

  // Draw snake
  for (int i = 0; i < snakeLength; i++) {
    display.fillRect(snakeX[i], snakeY[i], BOX_SIZE, BOX_SIZE, SSD1306_WHITE);
  }

  // Score
  display.setTextSize(1);
  display.setTextColor(SSD1306_WHITE);
  display.setCursor(2, 0);
  display.print("Score: ");
  display.print(snakeLength - 3);

  display.display();
}

void showGameOver() {
  display.clearDisplay();
  display.setTextSize(2);
  display.setTextColor(SSD1306_WHITE);
  display.setCursor(15, 20);
  display.print("GAME");
  display.setCursor(30, 40);
  display.print("OVER");
  display.display();

  delay(2000);
  resetGame();
}

void resetGame() {
  snakeLength = 3;
  snakeX[0] = 20; snakeY[0] = 20;
  dirX = 1; dirY = 0;
  gameOver = false;
  spawnFood();
}
