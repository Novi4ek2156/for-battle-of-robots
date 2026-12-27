<p align="right"><b>Язык / Language:</b> <a href="README.md">Русский</a> | English</p>

# Robot Version 2 — Robot #2 (Trapezoidal Chassis, 1 Brushless/Brushed Weapon Motor, Mini)

**Status:** Paused (needs power supply revision, soldering, final assembly)

This robot is also referred to as **"Small Robot"** and **"Robot #1"** (used for testing and layout prototyping).

---

### Description

Miniature combat robot with a 3D-printed trapezoidal chassis, a front belt-driven drum spinner, and 1 weapon motor (3D assembly uses an A2212 1000KV brushless motor; the test configuration also supports a brushed F130-08450 motor with an L9110S driver).

### Current Status (01.11.26, 29.11.26, 06.12.26, 25.12.26)

- **Stage:** 3D printing of the chassis is done (top cover remained on 29.11.26); the controller was migrated from Arduino Nano SuperMini + NRF24L01+ to **ESP32-C3 SuperMini** with **Wi-Fi** control and a custom Android app (`android-app/`).
- **Power issue:** the 3.7 V 550 mAh LiPo sags below 2.7 V after the Mini-360 buck converter, causing brownouts; the 06.12.26 schematic switches to a 3S 11.1 V LiPo (set Mini-360 output to **5.0 V** for ESP32-C3 and DRV8833).

### Schematics & Renders

![Robot v2 schematic](hardware/schematics/schem_robot_v2.png)

![Top view](images/cad_top_view.png)

![Components layout](images/cad_components_layout.png)

### Files

| Item | Location |
|---|---|
| Wiring schematics | `hardware/schematics/` |
| KOMPAS-3D models (`.m3d`, `.a3d`) — chassis & assembly | `models/m3d/body/` |
| KOMPAS-3D models (`.m3d`, `.a3d`) — electronics | `models/m3d/body/компоненты/` |
| KOMPAS-3D models (`.m3d`, `.a3d`) — weapon & A2212 | `models/m3d/weapons/` |
| 3D-printable models (`.stl`) — chassis, components, weapon | `models/stl/` |
| Renders, dimensioned drawings & print photos | `images/` |
| Receiver firmware (ESP32-C3 Wi-Fi) | `src/receiver/esp32c3_wifi_robot/` |
| Android control app (Wi-Fi) | `android-app/` |
| Tests | `tests/` |

### Specifications (01.11.26)

- **Dimensions:** 126.48 × 159.2 × 50.47 mm
- **Estimated mass (as of 01.11.26):** ~2.1 kg *(needs weight reduction for the MINI 1.5 kg class)*

### Components (Updated for Wi-Fi)

- **ESP32-C3 SuperMini** — 1 pc *(replaced Arduino Nano SuperMini + NRF24L01+)*
- **DRV8833** dual motor driver — 1 pc
- **N20** micro gearmotors (3 V, 200 RPM) — 2 pcs
- **F130-08450** drum motor + **L9110S** driver *(or A2212 13T 1000KV brushless + ESC)* — 1 pc
- **Mini-360** DC-DC step-down module — 1 pc
- **3S 11.1 V LiPo** battery
- Power switch, WAGO terminals

---

### ESP32-C3 SuperMini Pinout (Robot v2)

> [!IMPORTANT]
> `GPIO2`, `GPIO8`, and `GPIO9` on ESP32-C3 are strapping pins (`GPIO8` is the onboard inverted blue LED, `GPIO9` is the `BOOT` button), so they are not used for motor PWM.

#### 1. Drive Motors (`DRV8833` → 2× N20)

| DRV8833 Pin | ESP32-C3 SuperMini Pin | Function |
|---|---|---|
| **AIN1** | **GPIO0** | Left motor (forward / PWM) |
| **AIN2** | **GPIO1** | Left motor (reverse / PWM) |
| **BIN1** | **GPIO3** | Right motor (forward / PWM) |
| **BIN2** | **GPIO4** | Right motor (reverse / PWM) |
| **EEP (SLP)** | **GPIO5** | Driver enable (`HIGH` in firmware) |
| **VCC** | **5V** (from Mini-360) | Driver power (2.7–10.8 V supported) |
| **GND** | **GND** | Common ground with ESP32-C3 & battery |

#### 2. Drum Motor (`L9110S` → F130-08450)

| L9110S Pin | ESP32-C3 SuperMini Pin | Function |
|---|---|---|
| **A-1A** | **GPIO6** | Drum PWM (`0..255`) |
| **A-1B** | **GPIO7** | Reference pin (`LOW`) |
| **VCC** | **11.1 V** (LiPo) or **5V** | Drum motor power |
| **GND** | **GND** | Common ground |

*(If using an A2212 brushless motor + ESC instead of L9110S, connect the ESC signal wire to `GPIO6`.)*

#### 3. Power (`3S LiPo 11.1 V` → `Mini-360`)

- Set **Mini-360** output to **5.0 V** → feed **`5V`** on ESP32-C3 SuperMini and **`VCC`** on DRV8833.
- Tie all **`GND`** rails (LiPo, Mini-360, ESP32-C3, DRV8833, L9110S) together.

---

### Wi-Fi Control & Android App

- **Firmware:** `src/receiver/esp32c3_wifi_robot/esp32c3_wifi_robot.ino`
  - Starts Wi-Fi Access Point **`BattleBot_v2`** (password **`12345678`**)
  - TCP server: **`192.168.4.1:8001`**
  - Built-in failsafe: stops drive wheels after `500 ms` if connection drops or button is released
  - Commands (newline `\n` delimited): `FWD`, `BACK`, `LEFT`, `RIGHT`, `STOP`, `DRIVE <L> <R>`, `SPEED <30..100>`, `WEAPON <0..255>`, `WEAPON_OFF`, `ESTOP`, `ESTOP_OFF`, `PING`
- **Android App:** `android-app/` (based on `Izbyshka-app`)
  - **Prebuilt APK:** [`android-app/apk/BattleBot_v2.apk`](android-app/apk/BattleBot_v2.apk)
  - Connects to `192.168.4.1:8001` with explicit Wi-Fi network binding (`bindProcessToNetwork` / `wifiNetwork.socketFactory`) so control works even when mobile data is enabled
  - **Portrait mode:** hold-to-drive buttons (`FWD` / `BACK` / `LEFT` / `RIGHT`), speed selector, drum slider & toggle, `EMERGENCY STOP`
  - **Landscape mode (gamepad layout):** virtual analog joystick (`DRIVE <L> <R>`) on the left, large game-style weapon button (`ОРУЖИЕ ВКЛ/ВЫКЛ`) and drum power slider on the right, compact status/speed/E-STOP bar at the top

#### Android App Screenshots

| Portrait Mode (`MainActivity`) | Wi-Fi Connect (`ConnectActivity`) |
|---|---|
| ![Main screen (portrait)](images/app_main_portrait.png) | ![Connect screen](images/app_connect.png) |

**Landscape Mode (`MainActivity`):**

![Main screen (landscape)](images/app_main_landscape.png)
