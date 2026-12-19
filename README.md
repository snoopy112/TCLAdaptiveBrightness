# TCL TV Adaptive Brightness for NXTFRAME series

Adaptive brightness service for TCL NXTFRAME TV: A300, A400.
Also should works on any T653T01 platform.

## Description

A small Android service that reads the ambient light sensor and adjusts the TV
backlight accordingly, so the panel brightness follows the room lighting.

The service has no UI: tap the application icon once to start the service,
tap again to stop it. A short toast confirms the action.

- The ambient light sensor is polled continuously. Events arrive very often, so a
  new backlight level is applied only after it has been stable for several
  consecutive readings. This filters flicker and avoids spamming the TV's display
  service.
- Backlight is changed through the vendor TCL display service (`tcl_tv_display`)
  via a raw Binder transaction, because the vendor API is not available to
  third-party apps.
- The service runs in the foreground with an ongoing notification, so the system
  does not kill it while the TV is on.

<img src="screencap.png" height="540px">

## Brightness range

By default, the minimum brightness is `0` and the maximum is `100`. Both limits
are read from `res/values/values.xml`:

```xml
<integer name="limit_low">0</integer>
<integer name="limit_high">100</integer>
```

## Project structure

| File | Purpose                                                       |
| --- |---------------------------------------------------------------|
| `MainActivity.java` | Launcher entry point, toggles the service on and off.         |
| `LightSensor.java` | Foreground service: sensor listener and backlight control.    |
| `BacklightClient.java` | Raw Binder client for the TCL `tcl_tv_display` service.       |
| `AutoStart.java` | BroadcastReceiver for BOOT_COMPLETED, autostarts the service. |

## Build

Release build is signed with values from your own `keystore.properties`. Copy the
template and fill with your values before building a release APK file:

```sh
cp keystore.properties.example keystore.properties
```

The APK path: `app/release/TCLAdaptiveBrightness.apk`

## Autostart service

To start the service automatically after the TV boots, grant the autostart permission
with an ADB shell command for your TV's Android version:

#### Android 12

```sh
adb shell appops set tcl.adaptive.brightness APP_AUTO_START allow
```

#### Android 14

```sh
adb shell appops set tcl.adaptive.brightness AUTO_START allow
```

## Troubleshooting

* **Service does not start after boot** - disable the TCL Safety Guard service:
```sh
adb shell pm uninstall --user 0 com.tcl.guard
```
* **Service stops unexpectedly after OTA/firmware update** - re-run the autostart appops command
  above, TCL updates may reset app rules.
