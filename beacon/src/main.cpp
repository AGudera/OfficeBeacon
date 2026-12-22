#include <Arduino.h>
#include <BLEDevice.h>
#include <BLEAdvertising.h>
#include <FastLED.h>

constexpr uint8_t LED_PIN = 27;
constexpr uint8_t LED_COUNT = 25;
constexpr uint32_t FRAME_MS = 25;
constexpr uint32_t HEARTBEAT_PERIOD_MS = 1200;
constexpr uint8_t MAX_BRIGHTNESS = 20;
// Symmetric about the vertical axis; also works for serpentine rows.
constexpr bool HEART[LED_COUNT] = {
  0,0,0,0,0,
  0,1,0,1,0,
  0,1,1,1,0,
  0,0,1,0,0,
  0,0,0,0,0
};
constexpr uint16_t MAJOR = 1, MINOR = 1;
constexpr int8_t MEASURED_POWER = -59; // provisional RSSI at 1 m, not TX power
constexpr uint8_t UUID_BYTES[] = {
  0x42,0xA0,0x00,0x00,0x20,0x26,0x40,0x00,
  0x80,0x00,0x00,0x00,0x00,0x00,0x00,0x01
};
CRGB leds[LED_COUNT];
uint32_t lastStep = 0;
uint32_t heartEpoch = 0;

struct PulsePoint { uint16_t ms; uint8_t brightness; };
// Two gentle beats ("lub-dub"), followed by a resting phase.
constexpr PulsePoint PULSE[] = {
  {0,2}, {100,20}, {220,3}, {350,13},
  {520,2}, {1200,2}
};

uint8_t heartBrightness(uint32_t phase) {
  for (size_t i = 1; i < sizeof(PULSE)/sizeof(PULSE[0]); ++i) {
    if (phase <= PULSE[i].ms) {
      const auto a = PULSE[i-1];
      const auto b = PULSE[i];
      const int32_t delta = int32_t(b.brightness) - a.brightness;
      return uint8_t(int32_t(a.brightness) +
        delta * int32_t(phase-a.ms) / int32_t(b.ms-a.ms));
    }
  }
  return PULSE[0].brightness;
}

void setup() {
  Serial.begin(115200);
  FastLED.addLeds<WS2812B, LED_PIN, GRB>(leds, LED_COUNT);
  FastLED.setBrightness(MAX_BRIGHTNESS);
  FastLED.clear(true);
  BLEDevice::init("OfficeBeacon");
  BLEDevice::setPower(ESP_PWR_LVL_N0, ESP_BLE_PWR_TYPE_ADV);
  // Apple company ID (little endian), iBeacon type and length,
  // UUID, major/minor (big endian), calibrated RSSI.
  uint8_t payload[25] = {0x4C,0x00,0x02,0x15};
  memcpy(payload + 4, UUID_BYTES, 16);
  payload[20] = MAJOR >> 8; payload[21] = MAJOR & 0xff;
  payload[22] = MINOR >> 8; payload[23] = MINOR & 0xff;
  payload[24] = static_cast<uint8_t>(MEASURED_POWER);
  BLEAdvertisementData data;
  data.setFlags(0x04);
  data.setManufacturerData(std::string(reinterpret_cast<const char*>(payload), sizeof(payload)));
  BLEAdvertising* adv = BLEDevice::getAdvertising();
  // Keep the 30-byte iBeacon advertisement intact. The local name
  // is returned separately to active scanners, without enabling connections.
  BLEAdvertisementData scanResponse;
  scanResponse.setName("OfficeBeacon");
  adv->setAdvertisementType(ADV_TYPE_SCAN_IND);
  adv->setScanResponse(true);
  adv->setScanResponseData(scanResponse);
  adv->setMinInterval(800); // 500 ms, units of 0.625 ms
  adv->setMaxInterval(800);
  adv->setAdvertisementData(data);
  adv->start();
  Serial.println("OfficeBeacon: advertising requested; UUID 42A00000-2026-4000-8000-000000000001");
  for (uint8_t i = 0; i < LED_COUNT; ++i) {
    leds[i] = HEART[i] ? CRGB::Green : CRGB::Black;
  }
  FastLED.setBrightness(PULSE[0].brightness);
  FastLED.show();
  lastStep = heartEpoch = millis();
}
void loop() {
  const uint32_t now = millis();
  if (now - lastStep >= FRAME_MS) {
    lastStep = now;
    const uint32_t phase = (now - heartEpoch) % HEARTBEAT_PERIOD_MS;
    FastLED.setBrightness(heartBrightness(phase));
    FastLED.show();
  }
  delay(5);
}
