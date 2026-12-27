#include <WiFi.h>

// ============================================================
//            НАСТРОЙКИ WI-FI ТОЧКИ ДОСТУПА (ESP32-C3)
// ============================================================

const char* AP_SSID = "BattleBot_v2";
const char* AP_PASS = "12345678";
const uint16_t TCP_PORT = 8001;

WiFiServer server(TCP_PORT);
WiFiClient client;

// ============================================================
//         РАСПИНОВКА ESP32-C3 SUPERMINI (РОБОТ V2)
// ============================================================
//
// Ходовые моторы (DRV8833 -> 2x N20):
//   GPIO0 -> AIN1 (левый мотор)
//   GPIO1 -> AIN2 (левый мотор)
//   GPIO3 -> BIN1 (правый мотор)
//   GPIO4 -> BIN2 (правый мотор)
//   GPIO5 -> EEP / SLP (HIGH = драйвер включён)
//
// Оружие / барабан (L9110S -> F130-08450):
//   GPIO6 -> A-1A (ШИМ барабана)
//   GPIO7 -> A-1B (направление / LOW)
//
// Встроенный светодиод статуса:
//   GPIO8 -> LED_BUILTIN на ESP32-C3 SuperMini (инверсный: LOW = горит)
//
// ============================================================

const uint8_t LEFT_IN1  = 0;
const uint8_t LEFT_IN2  = 1;
const uint8_t RIGHT_IN1 = 3;
const uint8_t RIGHT_IN2 = 4;
const uint8_t DRV_SLEEP = 5;

const uint8_t WEAPON_IN1 = 6;
const uint8_t WEAPON_IN2 = 7;

const uint8_t STATUS_LED = 8;

const uint32_t PWM_FREQ = 20000;
const uint8_t  PWM_RES  = 8; // 0..255

// ============================================================
//                  СОСТОЯНИЕ РОБОТА И FAILSAFE
// ============================================================

int speedPercent = 100;
int weaponPwm = 0;
bool emergencyStop = false;

unsigned long lastCommandMs = 0;
const unsigned long FAILSAFE_TIMEOUT_MS = 500;

String rxBuffer = "";

// ============================================================
//                     ВСПОМОГАТЕЛЬНЫЕ
// ============================================================

int clampInt(int v, int lo, int hi) {
  if (v < lo) return lo;
  if (v > hi) return hi;
  return v;
}

void setStatusLed(bool on) {
  // На ESP32-C3 SuperMini светодиод на GPIO8 инверсный
  digitalWrite(STATUS_LED, on ? LOW : HIGH);
}

void setWheelPair(uint8_t pinA, uint8_t pinB, int speedVal) {
  speedVal = clampInt(speedVal, -255, 255);
  if (speedVal > 0) {
    ledcWrite(pinA, speedVal);
    ledcWrite(pinB, 0);
  } else if (speedVal < 0) {
    ledcWrite(pinA, 0);
    ledcWrite(pinB, -speedVal);
  } else {
    ledcWrite(pinA, 0);
    ledcWrite(pinB, 0);
  }
}

void driveWheels(int leftRaw, int rightRaw) {
  if (emergencyStop) {
    setWheelPair(LEFT_IN1, LEFT_IN2, 0);
    setWheelPair(RIGHT_IN1, RIGHT_IN2, 0);
    return;
  }

  int leftScaled  = (leftRaw * speedPercent) / 100;
  int rightScaled = (rightRaw * speedPercent) / 100;

  setWheelPair(LEFT_IN1, LEFT_IN2, leftScaled);
  setWheelPair(RIGHT_IN1, RIGHT_IN2, rightScaled);
}

void setWeapon(int pwmVal) {
  if (emergencyStop) {
    weaponPwm = 0;
    ledcWrite(WEAPON_IN1, 0);
    ledcWrite(WEAPON_IN2, 0);
    return;
  }

  weaponPwm = clampInt(pwmVal, 0, 255);
  ledcWrite(WEAPON_IN1, weaponPwm);
  ledcWrite(WEAPON_IN2, 0);
}

void stopAllMotors() {
  setWheelPair(LEFT_IN1, LEFT_IN2, 0);
  setWheelPair(RIGHT_IN1, RIGHT_IN2, 0);
  setWeapon(0);
}

// ============================================================
//                     ОБРАБОТКА КОМАНД TCP
// ============================================================

void handleCommand(String cmd) {
  cmd.trim();
  if (cmd.length() == 0) return;

  lastCommandMs = millis();

  if (cmd == "PING") {
    if (client && client.connected()) {
      client.println("PONG");
    }
    return;
  }

  if (cmd == "ESTOP") {
    emergencyStop = true;
    stopAllMotors();
    Serial.println(F("[SAFE] ESTOP ON"));
    if (client && client.connected()) client.println("OK ESTOP");
    return;
  }

  if (cmd == "ESTOP_OFF") {
    emergencyStop = false;
    Serial.println(F("[SAFE] ESTOP OFF"));
    if (client && client.connected()) client.println("OK ESTOP_OFF");
    return;
  }

  if (cmd == "STOP") {
    driveWheels(0, 0);
    return;
  }

  if (cmd == "FWD") {
    driveWheels(255, 255);
    return;
  }

  if (cmd == "BACK") {
    driveWheels(-255, -255);
    return;
  }

  if (cmd == "LEFT") {
    driveWheels(-255, 255);
    return;
  }

  if (cmd == "RIGHT") {
    driveWheels(255, -255);
    return;
  }

  if (cmd.startsWith("DRIVE ")) {
    int sp = cmd.indexOf(' ', 6);
    if (sp > 6) {
      int leftVal  = cmd.substring(6, sp).toInt();
      int rightVal = cmd.substring(sp + 1).toInt();
      driveWheels(leftVal, rightVal);
    }
    return;
  }

  if (cmd.startsWith("SPEED ")) {
    speedPercent = clampInt(cmd.substring(6).toInt(), 10, 100);
    Serial.print(F("[DRIVE] SPEED "));
    Serial.println(speedPercent);
    return;
  }

  if (cmd == "WEAPON_ON") {
    setWeapon(255);
    return;
  }

  if (cmd == "WEAPON_OFF") {
    setWeapon(0);
    return;
  }

  if (cmd.startsWith("WEAPON ")) {
    int val = cmd.substring(7).toInt();
    setWeapon(val);
    return;
  }
}

// ============================================================
//                            SETUP
// ============================================================

void setup() {
  Serial.begin(115200);
  delay(200);

  pinMode(STATUS_LED, OUTPUT);
  setStatusLed(false);

  pinMode(DRV_SLEEP, OUTPUT);
  digitalWrite(DRV_SLEEP, HIGH);

  ledcAttach(LEFT_IN1, PWM_FREQ, PWM_RES);
  ledcAttach(LEFT_IN2, PWM_FREQ, PWM_RES);
  ledcAttach(RIGHT_IN1, PWM_FREQ, PWM_RES);
  ledcAttach(RIGHT_IN2, PWM_FREQ, PWM_RES);
  ledcAttach(WEAPON_IN1, PWM_FREQ, PWM_RES);
  ledcAttach(WEAPON_IN2, PWM_FREQ, PWM_RES);

  stopAllMotors();

  WiFi.mode(WIFI_AP);
  WiFi.softAP(AP_SSID, AP_PASS);
  IPAddress ip = WiFi.softAPIP();

  server.begin();
  server.setNoDelay(true);

  Serial.println(F("=== BattleBot v2 ESP32-C3 Wi-Fi ==="));
  Serial.print(F("SSID: ")); Serial.println(AP_SSID);
  Serial.print(F("PASS: ")); Serial.println(AP_PASS);
  Serial.print(F("IP:   ")); Serial.println(ip);
  Serial.print(F("PORT: ")); Serial.println(TCP_PORT);
}

// ============================================================
//                            LOOP
// ============================================================

void loop() {
  // Принимаем нового клиента, если старый отключился
  if (!client || !client.connected()) {
    WiFiClient newClient = server.available();
    if (newClient) {
      if (client) client.stop();
      client = newClient;
      client.setNoDelay(true);
      rxBuffer = "";
      lastCommandMs = millis();
      Serial.println(F("[WIFI] Клиент подключён"));
      setStatusLed(true);
    } else {
      // Мигаем диодом в ожидании подключения
      setStatusLed(((millis() / 400) % 2) == 0);
      driveWheels(0, 0);
      delay(10);
      return;
    }
  }

  setStatusLed(true);

  // Читаем команды построчно (\n)
  while (client.available()) {
    char c = (char)client.read();
    if (c == '\n') {
      handleCommand(rxBuffer);
      rxBuffer = "";
    } else if (c != '\r') {
      if (rxBuffer.length() < 64) {
        rxBuffer += c;
      }
    }
  }

  // Failsafe: останавливаем колёса, если давно не было команд
  if (millis() - lastCommandMs > FAILSAFE_TIMEOUT_MS) {
    driveWheels(0, 0);
  }

  delay(5);
}
