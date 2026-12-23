# Device Intelligence v2.5.5

The APK adds the following fields to each authenticated `/presence/{uid}/{sessionId}` heartbeat:

- Device identity: manufacturer, model, device codename, product, hardware, SOC manufacturer/model.
- System: Android release/API/security patch, CPU ABI/core count, RAM total/available, storage total/free, screen resolution/density/refresh rate.
- Power: battery percentage/status/charging/temperature.
- App/health: app version/code, Shizuku status, extractor status, app health, diagnostic stage/message, last error title/message/time, error count, last extraction duration.

Admin status meanings:
- **SEHAT**: device online, Shizuku active, extractor responds, no current app error.
- **ADA ERROR**: app or extractor reports a current error, or Shizuku permission/service is unavailable.
- **PEMULIHAN / MEMASANG**: service reconnect or extraction is in progress.
- **OFFLINE**: no current heartbeat within the online window.

This diagnostic payload contains no IMEI, phone number, contacts, location, selected ZIP contents, or raw serial key.
