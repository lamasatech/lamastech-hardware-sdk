# Lamasa Kiosk Hardware SDK

Android SDK for controlling Lamasa kiosk hardware. Provides a unified API for device management, display control, networking, GPIO, and peripherals across all supported kiosk models.

## Table of Contents

- [Repository Structure](#repository-structure)
- [How to Add Lib to Your Project](#how-to-add-lib-to-your-project)
- [How to Use](#how-to-use)
- [API Reference](#api-reference)
  - [Device Info](#device-info)
  - [Power Management](#power-management)
  - [Display & Brightness](#display--brightness)
  - [LED Indicators](#led-indicators)
  - [System UI](#system-ui)
  - [GPIO & Relay Control](#gpio--relay-control)
  - [Package Management](#package-management)
  - [Launcher & Boot App](#launcher--boot-app)
  - [Network](#network)
  - [Ethernet](#ethernet)
  - [USB & Storage](#usb--storage)
  - [Screenshot](#screenshot)
  - [Logs](#logs)
  - [Diagnostics](#diagnostics)
  - [Firmware & System](#firmware--system)
  - [System Settings](#system-settings)
- [Serial (RFID & QR)](#serial-rfid--qr)
  - [RFID details and number helpers](#rfid-details-and-number-helpers)
  - [Recovery & health (advanced)](#recovery--health-advanced)
  - [Quick Example](#quick-example)
- [Supported Devices](#supported-devices)
- [Support Matrix](#support-matrix)
- [Error Handling](#error-handling)
- [Error Codes](#error-codes)
- [ProGuard](#proguard)
- [Troubleshooting](#troubleshooting)

---

## Repository Structure

- [`app/`](app/) — the SDK sample app: device management, display, LEDs, GPIO, network, package/launcher management, and RFID/QR.
- [`camera-sample/`](camera-sample/) — a separate sample for camera preview, face detection, mic input, and media playback.
- [`sample-apk/`](sample-apk/) — latest built APKs for both samples above (`hardware-sample-<version>.apk`, `camera-sample-<version>.apk`).
- For the SDK library itself (`kioskhardware-lib-<version>.aar`), check the [latest Release](https://github.com/lamasatech/lamastech-hardware-sdk/releases/latest).

---

## How to Add Lib to Your Project

1. Download the latest AAR from the [Releases page](https://github.com/lamasatech/lamastech-hardware-sdk/releases/latest) — each release attaches `kioskhardware-lib-<version>.aar` as a downloadable asset. Place it in your app's `libs/` directory. To build the [`app/`](app/) sample, save it as `app/libs/kioskhardware-release.aar`.
2. In `settings.gradle.kts`, add the JitPack repository:

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
    }
}
```

3. In your app's `build.gradle.kts`, add the SDK and the libraries it uses:

```kotlin
dependencies {
    implementation(files("libs/kioskhardware-lib-<version>.aar"))
    implementation("com.github.topjohnwu.libsu:core:6.0.0")
    implementation("com.github.topjohnwu.libsu:service:6.0.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.1")
    implementation("com.google.code.gson:gson:2.11.0")
    implementation("androidx.work:work-runtime-ktx:2.9.0")
    implementation("androidx.constraintlayout:constraintlayout:2.2.0")
}
```

4. Create an `App` class to initialize the SDK:

```kotlin
class App : Application() {
    override fun onCreate() {
        super.onCreate()
        DeviceManager.instance?.init(this)
    }
}
```

Or you can use AndroidX Startup:

```kotlin
class MainStartup : Initializer<Unit> {
    override fun create(context: Context) {
        DeviceManager.instance?.init(context)
    }

    override fun dependencies(): List<Class<out Initializer<*>>> = emptyList()
}
```

---

## How to Use

```kotlin
DeviceManager.instance?.device?.// ANY Function
```

We recommend using the Device object with dependency injection:

```kotlin
@Module
@InstallIn(SingletonComponent::class)
class AppModule {
    @[Singleton Provides]
    fun provideDevice(): Device {
        return DeviceManager.instance?.device!!
    }
}
```

---

## API Reference

### Device Info

---

```kotlin
fun getSerialNumber(): String
```
Device serial number

---

### Power Management

---

```kotlin
fun reboot(context: Context): Int
```
Restart the device immediately.

| Return | Description |
|:--|:--|
| `0` | A reboot mechanism was accepted. This does not guarantee the device will actually restart — no call can promise that, since a successful reboot kills the process before it can report anything. Use `getLastRebootAttempt`/`getLastRebootWasClean` after the fact to check. |
| `-1` | No mechanism could be issued at all (e.g. no root available, no system service present). |

> **Note:** return values are now uniform across all models. If your code checks for `== 1` on some models, update it to check for `== 0`.

---

```kotlin
fun getLastRebootAttempt(context: Context): String?
```
Report the most recent reboot attempt — which mechanism was used and its outcome. `null` if none has ever been made.

---

```kotlin
fun getLastRebootWasClean(context: Context): Boolean?
```
Report whether the reboot that preceded this boot ran cleanly. `true`/`false` once a reboot has been observed, `null` if none has been yet.

---

```kotlin
fun turnOff(context: Context): Int
```
Shut down the device.

---

```kotlin
fun scheduleReboot(context: Context, delay: Long, slot: String = "default")
fun scheduleReboot(context: Context, delay: Long, unit: TimeUnit, slot: String = "default")
```
Schedule a reboot after a delay.

| Parameter | Description |
|:--|:--|
| delay | Delay in **milliseconds** (or use the `TimeUnit` overload to be explicit) |
| unit | Unit for `delay`, if using the explicit overload |
| slot | Identifies this schedule, so more than one reboot can be scheduled independently — e.g. `slot = "1am"` and `slot = "3am"` don't replace each other. Defaults to `"default"` |

---

```kotlin
fun cancelScheduledReboot(context: Context, slot: String = "default")
```
Cancel a previously scheduled reboot for `slot`.

---

```kotlin
fun getScheduledRebootRecord(context: Context, slot: String = "default"): ScheduledRebootRecord?
```
Look up the status of a scheduled reboot for `slot` — when it was scheduled, when it fired, and its outcome. `null` if nothing has ever been scheduled for that slot.

```kotlin
data class ScheduledRebootRecord(
    val slot: String,
    val scheduledAtMillis: Long,
    val firedAtMillis: Long?,
    val outcome: String?
)
```

---

```kotlin
fun setTurnOffOnAlarm(offTime: String, onTime: String)
```
Arm a **one-shot** power off/on pair: fires once at the next occurrence of `offTime`/`onTime` and does not recur. For a recurring weekly schedule, use `setAutoPowerOnOff` below instead.

| Parameter | Description |
|:--|:--|
| offTime | Turn off time in 24h format, e.g. `"22:00"` |
| onTime | Turn on time in 24h format, e.g. `"08:00"` |

> **⚠️ Scheduling margins.** For a schedule to arm reliably: set the **off-time at least 5 minutes
> ahead of now**, and the **on-time at least 5 minutes after the off-time**. Very tight windows arm
> inconsistently on some hardware — the device may not power off at all, or only later. These
> margins apply to `setAutoPowerOnOff` below too.

---

```kotlin
fun setAutoPowerOnOff(
    enable: Boolean,
    week: IntArray?,
    onHour: Int, onMinute: Int,
    offHour: Int, offMinute: Int
)
```
Set scheduled power on/off with weekly recurrence.

| Parameter | Description |
|:--|:--|
| enable | `true` to enable, `false` to disable |
| week | 7 elements (Sun-Sat), `1` = enabled, `0` = disabled. Example: `intArrayOf(1,1,1,1,1,0,0)` for Mon-Fri |
| onHour / onMinute | Power on time (24h format) |
| offHour / offMinute | Power off time (24h format) |

> **Note:** the same 5-minute scheduling margins from `setTurnOffOnAlarm` above apply here too.
> `setAutoPowerOnOff` also returns `Unit`, so it cannot tell you whether a schedule actually armed.
> Real-hardware behavior varies by unit/firmware — some boards accept the call but never actually
> power-cycle. Always confirm with `getAutoPowerSchedule()` below (and, before relying on this in a
> production kiosk deployment, a physical power-cycle test on your specific unit).

---

```kotlin
fun getAutoPowerSchedule(): AutoPowerSchedule
```
Read back the power off/on pair the device currently has armed, as the device itself reports it — the counterpart to `setAutoPowerOnOff`. Use it to confirm a schedule actually took effect, to show an operator what is armed, or to detect that a schedule has lapsed. Throws `NotSupportedMethodException` on models where the armed schedule can't be read back.

```kotlin
data class AutoPowerSchedule(
    val enabled: Boolean,
    val nextPowerOff: String?,
    val nextPowerOn: String?,
)
```

| Field | Description |
|:--|:--|
| enabled | Whether the schedule below is armed. The times persist after a cancel, so this is the authoritative field — check it first. |
| nextPowerOff | Power-off time, or `null` if never set. **Format varies by model** — see note below. |
| nextPowerOn | Power-on time, or `null` if never set. **Format varies by model** — see note below. |

> **Note on format:** `nextPowerOff`/`nextPowerOn` are opaque, device-reported display strings, not
> a single fixed format across models. For example, on `RK3566` they're a resolved absolute
> timestamp (`"yyyy-MM-dd HH:mm"`); on `Zentron` they're the raw armed time plus its weekday
> repeat mask (`"HH:mm days=[0,1,2,3,4,5,6]"`, Sun=0). Treat them as text to display to an
> operator, not as a format to parse — if you need to parse it, check the actual value returned on
> your target model first.

---

### Display & Brightness

---

```kotlin
fun setBrightness(context: Context, brightness: Int)
```
Set screen brightness.

| Parameter | Description |
|:--|:--|
| brightness | Brightness as a percentage, **0-100** on every model. Higher value = brighter. |

---

```kotlin
fun getBrightness(context: Context): Int
```
Read the main screen's brightness as a percentage, **0-100**. `setBrightness(context, getBrightness(context))` leaves the screen unchanged.

---

```kotlin
fun setLcdBrightness(screenId: Int, brightness: Int): Int
```
Set brightness per screen (dual-screen support).

| Parameter | Description |
|:--|:--|
| screenId | `0`: Main screen, `1`: Secondary screen |
| brightness | Brightness value (**0-255**). Higher value = brighter. |

---

```kotlin
fun setLcdBackLight(brightness: Int): Int
```
Set primary screen backlight brightness. On `RK3566` this does nothing and returns `0`. Use `setBrightness` instead.

| Parameter | Description |
|:--|:--|
| brightness | Backlight brightness value (**0-255**) |

---

```kotlin
fun setEDPBackLight(brightness: Int): Int
```
Set secondary screen (EDP) backlight brightness. On `RK3566` this does nothing and returns `0`.

| Parameter | Description |
|:--|:--|
| brightness | Backlight brightness value (**0-255**) |

---

```kotlin
fun setRotation(rotationDegree: String?)
```
Set screen rotation.

| Parameter | Description |
|:--|:--|
| rotationDegree | `"0"`, `"90"`, `"180"`, or `"270"` |

---

```kotlin
fun setDisplayRotation(screenId: Int, degree: Int)
```
Set rotation per screen.

| Parameter | Description |
|:--|:--|
| screenId | `0`: Main screen, `1`: Secondary screen |
| degree | `0`, `90`, `180`, or `270` |

---

```kotlin
fun getDisplayRotation(screenId: Int): Int
```
Get current rotation angle for a screen.

| Return | Description |
|:--|:--|
| Int | Rotation angle: `0`, `90`, `180`, or `270` |

---

```kotlin
fun setLcdBackLightEnable(screenId: Int, enable: Boolean): Int
```
Turn screen backlight on or off. On `RK3566` only the main screen (`0`) is supported.

| Parameter | Description |
|:--|:--|
| screenId | `0`: Main screen, `1`: Secondary screen |
| enable | `true`: on, `false`: off |

---

```kotlin
fun getLcdBackLightEnable(screenId: Int): Int
```
Get screen backlight status. On `RK3566`, `Zentron` and `Zentron21` only the main screen (`0`) is supported.

| Return | Description |
|:--|:--|
| Int | `1`: on, `0`: off |

---

```kotlin
fun setTimeOut(context: Context, timeout: Int, callback: (Result<Boolean>) -> Unit)
```
Set screen timeout (auto-sleep).

| Parameter | Description |
|:--|:--|
| timeout | Value in milliseconds (e.g. `60000` = 1 minute). `0` or less = never sleep. Values above 30 minutes are capped at 30 minutes |
| callback | `Success` once the new timeout is confirmed, otherwise `Failure` |

Any timeout other than never also turns off Android's "Stay awake while charging" option, because the screen would otherwise stay on. The callback gets `Failure` if that option stays on.

---

```kotlin
fun getTimeOut(context: Context): Int
```
Read the current screen timeout in milliseconds.

| Return | Description |
|:--|:--|
| Int | Timeout in milliseconds. `Int.MAX_VALUE` = never, `-1` = can't be read |

---

```kotlin
fun setScreenOutputs(lvds: Boolean, hdmi: Boolean, vp1: Boolean, autoRestoreSeconds: Int): Int
```
Turn each display output on or off while the device stays awake and interactive, e.g. to hide the screen while a technician works remotely. A restart turns every output back on. Returns `0` on success, negative on failure.

| Parameter | Description |
|:--|:--|
| lvds | Main LVDS/eDP panel: `true` = on, `false` = off |
| hdmi | HDMI output: `true` = on, `false` = off |
| vp1 | Secondary screen: `true` = on, `false` = off |
| autoRestoreSeconds | When any output is turned off, turn all of them back on after this many seconds. `0` = no timer (not recommended in production) |

```kotlin
// Turn every screen off for up to 5 minutes
device.setScreenOutputs(lvds = false, hdmi = false, vp1 = false, autoRestoreSeconds = 300)

// Turn them back on early
device.setScreenOutputs(lvds = true, hdmi = true, vp1 = true, autoRestoreSeconds = 0)
```

---

```kotlin
fun isScreenBlanked(output: ScreenOutput): Int
```
Check whether an output is currently turned off by `setScreenOutputs`. A screen that is off because of the normal screen timeout doesn't count.

| Return | Description |
|:--|:--|
| Int | `1`: turned off, `0`: on, negative: error |

---

### LED Indicators

> Check `Model.isSupportLed` before calling LED methods.

---

```kotlin
fun toggleRedLight(value: Int): Int
fun toggleWhiteLight(value: Int): Int
```
Toggle individual LED lights. `1` = on, `0` = off.

> **Deprecated:** still works, but use `setLightChannel(color, on)` instead.

---

```kotlin
fun turnOnGreenLight()
fun turnOnRedLight()
fun turnOnWhiteLight()
```
Turn on a specific LED color.

> **Deprecated:** still works, but use `turnOnLight(color)` instead.

---

```kotlin
fun turnOffLight(): Int
```
Turn off all LED lights. Returns `0` on success, `-1` on failure.

---

```kotlin
fun turnOffRedGreenLight()
```
Turn off red and green lights only.

> **Deprecated:** still works, but use `setLightChannel(color, false)` for `RED` and `GREEN` instead.

---

```kotlin
fun isSupportRed(): Boolean
```
Check if the red LED is supported by the device firmware.

> **Deprecated:** still works, but use `getSupportedLightColors()` instead.

---

```kotlin
fun getSupportedLightColors(): Set<LedColor>
```
Which colour channels this board has. Every current board has `LedColor.RED`, `LedColor.GREEN` and `LedColor.WHITE`.

---

```kotlin
fun turnOnLight(color: LedColor): Int
```
Show one colour only: all channels off, then this one on. Returns `0` on success, `-1` on failure or when the colour isn't on the board.

---

```kotlin
fun setLightChannel(color: LedColor, on: Boolean): Int
```
Switch one channel and leave the others, to mix colours (e.g. `RED` + `GREEN`). Returns `0` on success, `-1` on failure or when the colour isn't on the board.

> Mixing is a rough guide only: it depends on the light's hardware and may differ from model to model. Usually `RED` + `GREEN` looks light yellow, `RED` + `WHITE` pink, `GREEN` + `WHITE` pale green. Check on the target kiosk before relying on a mixed colour.

---

### System UI

---

```kotlin
fun setStatusBar(context: Context, enable: Boolean): Int
```
Show or hide the status bar. `true` = show, `false` = hide.

---

```kotlin
fun setStatusBarDrag(enable: Boolean): Int
```
Enable or disable status bar pull-down. `true` = allow drag, `false` = disable. On `Zentron` and `Zentron21` this also blocks swiping in the navigation bar.

---

```kotlin
fun setNavigationBar(enable: Boolean): Int
```
Show or hide the navigation bar. `true` = show, `false` = hide.

---

```kotlin
fun setGestureBar(enable: Boolean): Int
```
Enable or disable gesture navigation. `true` = enable, `false` = disable.

---

```kotlin
fun hideStatusBarAndDisableGestureBar(context: Context): Int
```
Convenience call for kiosk lockdown — hides the status bar, navigation bar, and gesture bar in
one call.

---

```kotlin
fun showStatusBarAndEnableGestureBar(context: Context): Int
```
Reverse of `hideStatusBarAndDisableGestureBar` — shows the status bar, navigation bar, and gesture
bar in one call.

---

### GPIO & Relay Control

---

```kotlin
fun getIOPortStatus(port: Int): Int
```
Read the status of a GPIO port.

---

```kotlin
fun getGpioDirection(gpioNumber: Int): Int
```
Get the direction of a GPIO pin.

---

```kotlin
fun setGpioDirection(port: Int, direction: Int, value: Int): Int
```
Set GPIO direction and value.

---

```kotlin
fun setRelayIoMode(mode: Int, delay: Int): Int
```
Set relay I/O mode.

| Parameter | Description |
|:--|:--|
| mode | Relay mode |
| delay | Delay in seconds |

---

```kotlin
fun getRelayIoMode(): Int
fun setRelayIoValue(value: Int): Int
fun getRelayIoValue(): Int
```
Get/set relay I/O state.

---

```kotlin
fun applyOpenRelay(mode: ModeOptions, delaySec: Int)
```
Open relay (e.g. unlock a door) for a duration.

| Parameter | Description |
|:--|:--|
| mode | `ModeOptions.MODE0_LOW`, `MODE0_HIGH`, `MODE1`, or `MODE2` |
| delaySec | Duration in seconds |

---

```kotlin
fun applyCloseRelay(mode: ModeOptions)
```
Close relay (e.g. lock a door).

---

### Package Management

---

```kotlin
fun silentInstall(context: Context, path: String)
```
Install an APK silently.

| Parameter | Description |
|:--|:--|
| path | Full path to the APK file |

---

```kotlin
fun silentUninstall(packageId: String)
```
Uninstall an app silently.

| Parameter | Description |
|:--|:--|
| packageId | Package name of the app to uninstall |

---

```kotlin
fun setAllowUninstall(context: Context, allowed: Boolean)
```
Allow or block app uninstallation on the device. `false` for kiosk lockdown.

---

### Launcher & Boot App

---

```kotlin
fun setDefaultLauncher(context: Context, packageName: String): Int
```
Set an app as the default home launcher.

---

```kotlin
fun setDefaultLauncher(context: Context, componentName: ComponentName): Int
```
Set a specific activity as the default home launcher.

---

```kotlin
fun getDefaultLauncher(context: Context): String?
```
Get the current default launcher package name.

---

```kotlin
fun setSystemBootApp(packageName: String): Int
```
Set an app to auto-start on device boot.

- If the app has no launcher icon, specify the class name: `com.example.app/.MainActivity`

---

```kotlin
fun getSystemBootApp(): String?
```
Get the current auto-start app package name.

---

```kotlin
fun setDaemonsActivity(packageName: String?, timeMillisecond: Long, broadcastEnable: Boolean): Int
```
Set up a daemon to keep an app alive (auto-restart if killed).

| Parameter | Description |
|:--|:--|
| packageName | Package name to guard. Use `/` to specify class: `com.example.app/.MainActivity` |
| timeMillisecond | Interval to check and restart the app (in milliseconds) |
| broadcastEnable | Whether to send a broadcast when the app exits |

| Returns | Meaning |
|:--|:--|
| `0` | Success, confirmed by the device (`S3568` only) |
| `1` | Request sent, but this model can't confirm it (`RK3566`, `RK3576`) |
| Negative, e.g. `-1` | Failure |

Check for `< 0` to detect a failure. Don't call it on the main thread: it can block for about a second.

---

```kotlin
fun getDaemonsActivity(): String?
```
Get the currently guarded app package name.

---

```kotlin
fun isDaemonsActivityVerifiable(): Boolean
```
`true` when this model confirms `setDaemonsActivity` and reads the guarded app back. Use it to choose between the device's own daemon and your own watchdog. Currently `true` only on `S3568`.

---

### Network

---

```kotlin
fun netGetCurrentNetType(context: Context): String?
```
Get the current network connection type.

| Return | Description |
|:--|:--|
| `"WIFI"` | Connected via WiFi |
| `"ETH"` | Connected via Ethernet |
| `"MOBILE"` | Connected via mobile network |
| `"UNKNOWN"` | Unknown or not connected |

---

```kotlin
fun netGetMacAddress(context: Context, type: String?): String?
```
Get the MAC address of a network interface.

| Parameter | Description |
|:--|:--|
| type | `"eth0"`: Ethernet, `"eth1"`: Ethernet 1, `"wlan0"`: WiFi |

---

```kotlin
fun netSetNetWork(context: Context, type: String?, enable: Boolean): Int
```
Enable or disable a network interface.

| Parameter | Description |
|:--|:--|
| type | `"eth0"`, `"eth1"`, `"wlan0"`, or `"mobile"` |
| enable | `true`: enable, `false`: disable |

---

```kotlin
fun netGetNetWork(context: Context, type: String?): Int
```
Get network switch status. Returns `1` = open, `0` = closed.

---

```kotlin
fun netSetNetWorkModel(type: String?, model: Int, ip: String?, gaw: String?, mask: String?, dns1: String?, dns2: String?): Int
```
Set network connection mode (static or dynamic).

| Parameter | Description |
|:--|:--|
| type | `"eth0"`, `"eth1"`, `"wlan0"`, or `"mobile"` |
| model | `0`: dynamic (DHCP), `1`: static |
| ip, gaw, mask, dns1, dns2 | Static mode parameters |

> For WiFi, this modifies the currently connected network. WiFi must be connected first.

---

```kotlin
fun netGetNetWorkModel(context: Context, type: String?): Int
```
Get network connection mode. Returns `0` = dynamic, `1` = static.

---

```kotlin
fun netGetWifiRssi(context: Context, level: Int): Int
```
Get WiFi signal strength level.

| Parameter | Description |
|:--|:--|
| level | Number of levels to divide signal into (e.g. `5` for 5 levels) |

---

```kotlin
fun netSetWifiAp(context: Context, enable: Boolean): Int
```
Enable or disable WiFi hotspot.

> WiFi hotspot and WiFi are mutually exclusive. Enabling hotspot will automatically turn off WiFi.

---

```kotlin
fun netGetWifiAp(context: Context): Int
```
Get WiFi hotspot status. Returns `1` = open, `0` = closed.

---

```kotlin
fun netSetWifiConnect(context: Context, account: String?, pwd: String?, type: Int, mode: Int, info: NetworkInfo?): Int
```
Connect to a WiFi network.

| Parameter | Description |
|:--|:--|
| account | WiFi SSID |
| pwd | Password |
| type | Encryption: `0` = Open, `1` = WEP, `2` = WPA/WPA2 |
| mode | `0`: dynamic (DHCP), `1`: static |
| info | Static IP configuration (required when mode = 1) |

---

```kotlin
fun netGetNetWorkInf(context: Context, type: String?): NetworkInfo?
```
Get current network information (IP, gateway, mask, DNS).

---

```kotlin
fun netGetImeiNumber(context: Context): String?
fun netGetIccidNumber(context: Context): String?
fun netGetImsiNumber(context: Context): String?
```
Get mobile network identifiers (IMEI, ICCID, IMSI). Returns `null` when the value can't be read.

---

```kotlin
fun setMobileDataEnabled(context: Context?, enabled: Boolean): Boolean
```
Enable or disable mobile data.

---

```kotlin
fun netSetNetworkProtect(enable: Boolean, type: Int, time: Long, ipInternet: String?, ipIntranet: String?, logPath: String?, reboot: Boolean): Int
```
Set up network guard/watchdog to automatically detect and repair network issues.

| Parameter | Description |
|:--|:--|
| enable | `true`: enable, `false`: disable |
| type | `0`: Automatic, `1`: Ethernet, `2`: WiFi, `3`: Mobile |
| time | Re-diagnosis interval (min 3 minutes) |
| ipInternet | External IP to ping |
| ipIntranet | Internal IP to ping |
| logPath | Log file path |
| reboot | `true`: restart device on repair failure, `false`: enter sleep mode |

On **RK3576**, `ipIntranet`, `logPath` and `reboot` are ignored.

---

```kotlin
fun netGetNetworkProtectEnable(): Int
```
Get network guard status. Returns `1` = enabled, `0` = disabled.

---

```kotlin
fun netGetNetworkProtectConfig(): List<String?>?
```
Get network guard config. The returned list depends on the model:

- **S3568:** `[type, interval, external IP, internal IP, log path, reboot flag]`
- **Zentron21:** `[enabled, type, interval (minutes), external IP, internal IP, log path, reboot flag, last status code, check count, repaired count, failed count, status text]`
- **RK3576:** the same 12 positions as Zentron21. Only `enabled`, `type`, `interval (minutes)` and `external IP` hold values; the reboot flag is always `0` and the rest are `null`.

---

```kotlin
fun readNetworkProtectPolicy(): NetworkProtectPolicy
```
Read the network guard settings back in the same form on every model. A `null` field could not be verified.

The result has `enabled`, `type`, `time`, `ipInternet`, `ipIntranet`, `logPath` and `reboot`.

---

```kotlin
fun netSetNetworkPriority(types: Array<String?>?): Int
```
Set network priority (takes effect after reboot).

| Parameter | Description |
|:--|:--|
| types | Priority from high to low, e.g. `arrayOf("eth0", "wlan0", "mobile")` |

---

```kotlin
fun netGetNetworkPriority(): Array<String?>?
```
Get current network priority order. Only `S3568` reads the configured order. The other models always return Android's default order: `eth0`, `wlan0`, `mobile`.

---

```kotlin
fun netSetNetworkMultiEnable(context: Context, enable: Boolean, callback: (Result<Int>) -> Unit)
```
Enable or disable multi-network coexistence (takes effect after reboot).

> Use with network priority. Put the external network type first.

---

```kotlin
fun netGetNetworkMultiEnable(context: Context, callback: (Result<Int>) -> Unit)
```
Get multi-network coexistence status.

---

### Ethernet

---

```kotlin
fun setEthernetState(enable: Boolean)
```
Enable or disable the ethernet interface.

---

```kotlin
fun getEthernetState(): Boolean
```
Get ethernet state. Returns `true` = enabled.

---

```kotlin
fun getEthIPAddress(context: Context): String?
```
Get the current ethernet IP address.

---

```kotlin
fun getEthMacAddress(context: Context): String?
```
Get the ethernet MAC address.

---

```kotlin
fun setEthIPAddress(mIpaddr: String?, mMask: String?, mGw: String?, mDns: String?)
```
Set static ethernet IP configuration.

| Parameter | Description |
|:--|:--|
| mIpaddr | IP address |
| mMask | Subnet mask |
| mGw | Gateway |
| mDns | DNS server |

---

```kotlin
fun setTimeFromNetwork(autoTimeStatus: Boolean, context: Context?): Boolean
```
Enable or disable automatic time sync from network.

---

### USB & Storage

---

```kotlin
fun setUsbPower(value: Int): Int
```
Control USB port power. `1` = on, `0` = off.

---

```kotlin
fun getSDCardPath(context: Context): String?
```
Get the SD card mount path.

---

```kotlin
fun setFanOnOff(isEnabled: Int)
```
Control the cooling fan. `1` = on, `0` = off.

---

```kotlin
suspend fun removeUnusedSharedLibraries(): SharedLibraryCleanupResult
```
Regular cleanup: uninstalls old, unused versions of shared libraries, such as those left behind by Chrome/WebView updates. App caches are **not** touched, and Android refuses to remove versions still in use. Requires root.

The result has `success`, `removed`, `kept`, `freedBytes`, `freePercentAfter`, `durationMs` and `error`.

---

```kotlin
suspend fun getTotalCacheBytes(): Long?
```
Total size of all apps' caches in bytes, or `null` if it can't be measured. Use it to decide whether `trimCaches()` is worth it (e.g. only when caches are over 500 MB). Requires root.

---

```kotlin
suspend fun trimCaches(): TrimCachesResult
```
Emergency cleanup only: clears the caches of **all** apps and removes unused Chrome/WebView library copies. App data is never touched. It can take several minutes, and your app decides when to call it (e.g. when free space is below 15%). Requires root.

The result has `success`, `freedBytes`, `freeBytesBefore`, `freeBytesAfter`, `freePercentAfter`, `durationMs` and `error`.

---

### Screenshot

---

```kotlin
fun getScreenShot(filePath: String): Int
```
Take a screenshot and save to the specified path.

| Parameter | Description |
|:--|:--|
| filePath | File path to save the image |

---

```kotlin
fun getScreenShotBitmap(): Bitmap?
```
Take a screenshot and return it as a Bitmap.

---

### Logs

---

```kotlin
fun pullSystemLogs(filePath: String): Int
```
Capture the device's system logcat (point-in-time) and write it to `filePath`. Returns `0` on success, refer to error code otherwise.

| Parameter | Description |
|:--|:--|
| filePath | File path to save the captured log to |

---

### Diagnostics

---

```kotlin
fun pullDropBoxEntries(filePath: String): Int
```
Dump Android's DropBoxManager entries (crash, ANR, watchdog, boot events) to `filePath`.

---

```kotlin
fun pullTombstones(filePath: String): Int
```
Copy native crash dumps (`debuggerd` tombstones) to `filePath`.

---

```kotlin
fun pullAnrTraces(filePath: String): Int
```
Copy ANR thread dumps to `filePath`.

---

```kotlin
fun pullCrashLogs(filePath: String): Int
```
Capture only the crash logcat buffer (uncaught exceptions, native crash summaries) to `filePath`.

---

```kotlin
fun pullBugReport(filePath: String): Int
```
Trigger a full `bugreportz` capture (logcat + dropbox + tombstones + dumpsys + kernel log) and copy the resulting archive to `filePath`.

---

```kotlin
fun pullLastKernelLog(filePath: String): Int
```
Read the persisted kernel log from before the last reset — the only source that can capture a hang before Android's framework was far enough along to log anything itself (e.g. stuck on a boot splash).

---

```kotlin
fun pullCurrentKernelLog(filePath: String): Int
```
Capture the current boot's live kernel ring buffer (`dmesg`) to `filePath`.

---

```kotlin
fun pullLastUserspaceLog(filePath: String): Int
```
Read the persisted userspace/logcat log from before the last reset to `filePath` — the logcat-side counterpart of `pullLastKernelLog`.

---

```kotlin
fun pullBootProgressLog(filePath: String): Int
```
Extract boot milestone markers (`preload`, `pms_ready`, `ams_ready`, `enable_screen`, ...) to `filePath` — shows exactly how far boot got before a hang.

---

```kotlin
fun getBootTimings(): String?
```
Report every `ro.boottime.*` property — per-service `init` start timestamps for the current boot.

| Return | Description |
|:--|:--|
| String? | Populated on Android 9+ builds with standard AOSP `init`; `null` on older or heavily customized `init` |

---

```kotlin
fun getLastBootReason(): String?
```
Report why the last boot happened. Falls back to parsing the kernel's own restart-command log line when the platform's boot-reason property is unset.

---

```kotlin
fun getLastBootInfo(context: Context): LastBootInfo
```
Report when the kiosk last started and why. Covers every restart (power cut, power button, scheduled power-on, another app), not only the ones made through the SDK. It may take a few seconds, so call it off the main thread.

| Field | Description |
|:--|:--|
| bootTime | When the kiosk last started (epoch milliseconds). Save it and compare later to tell whether the kiosk has restarted |
| reason | Android's reason for this boot, e.g. `reboot`, `shutdown`, `kernel_panic`. `null` if the device recorded none |
| initiatedBySdk | `true` if the SDK's `reboot()` or `scheduleReboot()` caused it |
| wasClean | Whether Android shut down properly before this boot. `null` if unknown |

---

```kotlin
fun getBootReasonHistory(): String?
```
Report the `bootstat`-maintained history of the last few reboot reasons with timestamps.

| Return | Description |
|:--|:--|
| String? | Requires Android 9+'s `bootstat` service; `null` on older platforms |

---

```kotlin
fun pullPowerManagerState(filePath: String): Int
```
Dump the power manager's internal state (`dumpsys power`) to `filePath` — wakefulness, whether boot fully completed, plug type, screen state.

---

```kotlin
fun getPowerSupplyStatus(context: Context): String?
```
Report power/charger state. Combines raw driver `power_supply` data with the OS-level battery summary, so it works even on boards whose kernel exposes no power sysfs nodes.

---

```kotlin
fun getWatchdogBootStatus(): String?
```
Read the Linux hardware watchdog device's boot status, if exposed. A nonzero value means the previous boot ended via a watchdog reset rather than a clean reboot.

---

```kotlin
fun getThermalZones(): String?
```
Read every thermal sensor's type and temperature.

---

```kotlin
fun getCpuThrottleState(): String?
```
Report each CPU core's current clock speed against its maximum — whether thermal/power throttling is actively reducing performance right now.

---

```kotlin
fun getKernelTaintFlags(): String?
```
Read the kernel taint flags. A nonzero value indicates the kernel has loaded an out-of-tree module or hit another taint condition since boot.

---

```kotlin
fun getDataPartitionMountMode(): String?
```
Report the current mount line for `/data` — detects a silent read-only remount, a common symptom of eMMC/filesystem corruption.

---

```kotlin
fun getStorageWearInfo(): String?
```
Read eMMC wear indicators (`life_time`, `pre_eol_info`) — an early-warning signal before corruption sets in.

---

```kotlin
fun pullDiskStats(filePath: String): Int
```
Dump free-space and write-latency statistics (`/data`, `/cache`, `/system`) to `filePath`. A nearly-full `/data` partition is a common cause of hangs and crash loops.

---

```kotlin
fun pullFilesystemErrors(filePath: String): Int
```
Copy every filesystem-corruption/storage-I/O-error kernel log line to `filePath`.

---

```kotlin
fun pullMemoryInfo(filePath: String): Int
```
Dump system-wide memory usage (`dumpsys meminfo`) to `filePath`.

---

```kotlin
fun pullMemoryPressureEvents(filePath: String): Int
```
Copy every low-memory-killer/OOM-killer kernel log line to `filePath` — direct evidence of memory pressure causing a crash loop.

---

```kotlin
fun getInitServiceStates(): String?
```
Report the state (`running`, `stopped`, `restarting`, ...) of every `init`-managed system service. A service stuck restarting outside its expected lifecycle is a direct signal of where boot is failing.

---

```kotlin
fun getEncryptionState(): String?
```
Report the device's storage encryption state and type.

---

```kotlin
fun getSystemLoadAverage(): String?
```
Report the kernel's load average and system uptime — a coarse, general-purpose health signal.

---

```kotlin
fun pullSelinuxDenials(filePath: String): Int
```
Copy every SELinux denial (`avc: denied`) from the current kernel log to `filePath` — a policy silently blocking something is a common, otherwise-invisible cause of stuck or partially-broken behavior.

---

```kotlin
fun pullDisplayTimingStats(filePath: String): Int
```
Dump display frame-timing statistics (`dumpsys SurfaceFlinger --timestats -dump`) to `filePath` — useful for detecting a hung or severely janky display.

---

```kotlin
fun pullConnectivityInfo(filePath: String): Int
```
Dump `dumpsys connectivity` (active network, transport type, validated state) to `filePath`.

---

```kotlin
fun getNetworkInterfaceState(): String?
```
Read raw `ip addr`/`ip route` output — ground-truth interface/IP/gateway state independent of Android's `ConnectivityManager` bookkeeping.

---

```kotlin
fun pullWifiInfo(filePath: String): Int
```
Dump `dumpsys wifi` (supplicant state, RSSI, last disconnect reason) to `filePath`.

---

```kotlin
fun getInternetConnectivityStatus(context: Context): String?
```
Report the active network's transport and whether the OS considers it to have validated internet access — a stronger signal than "an interface is up."

---

```kotlin
fun pullProcessExitReasons(context: Context, filePath: String): Int
```
Write this app's historical process exit reasons (crash/ANR/low-memory/native-crash) to `filePath`.

| Return | Description |
|:--|:--|
| Int | `0` on success, `-1` below API 30 or on failure |

---

### Firmware & System

---

```kotlin
fun updateFirmware(filePath: String)
```
Start an OTA firmware update.

| Parameter | Description |
|:--|:--|
| filePath | Path to the firmware update file |

---

```kotlin
fun setTimeZone(context: Context, zone: String): Boolean
```
Set the device timezone (e.g. `"Asia/Riyadh"`).

---

```kotlin
fun getNtpServer(): String?
fun setNtpServer(url: String)
```
Get or set the NTP server URL (e.g. `"pool.ntp.org"`).

---

```kotlin
fun setVolume(context: Context?, volume: Int): Int
```
Set the device volume, **0-100** on every model. Returns `0` on success, `-1` on failure.

---

### System Settings

Read and write Android system, secure, and global settings via the Enterprise Agent. All calls are asynchronous with callbacks.

---

```kotlin
// System settings
fun sysSettingPutInt(name: String?, value: Int, callback: (Result<Boolean>) -> Unit)
fun sysSettingGetInt(name: String?, callback: (Result<Int>) -> Unit)
fun sysSettingPutString(name: String?, value: String?, callback: (Result<Boolean>) -> Unit)
fun sysSettingGetString(name: String?, callback: (Result<String>) -> Unit)
// Also available: PutLong, GetLong, PutFloat, GetFloat

// Secure settings
fun secureSettingPutInt(name: String?, value: Int, callback: (Result<Boolean>) -> Unit)
fun secureSettingGetInt(name: String?, callback: (Result<Int>) -> Unit)
// Also available: PutLong, GetLong, PutString, GetString, PutFloat, GetFloat

// Global settings
fun globalSettingPutInt(name: String?, value: Int, callback: (Result<Boolean>) -> Unit)
fun globalSettingGetInt(name: String?, callback: (Result<Int>) -> Unit)
// Also available: PutLong, GetLong, PutString, GetString, PutFloat, GetFloat
```

---

```kotlin
fun grantAccessibilityPermission(componentName: String?, callback: (Result<Boolean>) -> Unit)
```
Grant accessibility permission to a service.

| Parameter | Description |
|:--|:--|
| componentName | e.g. `"com.your.app/.YourAccessibilityService"` |

---

## Serial (RFID & QR)

`SerialManager` reads RFID cards and QR/barcode payloads over the device's serial ports. It exposes three independent access patterns — a one-shot suspend read, a continuous `Flow`, and a callback — for RFID and QR separately, so you can pick whichever fits a given screen.

---

```kotlin
class SerialManager(context: Context? = null)
```
Create one `SerialManager` per screen/session that needs scanning. Pass `context` (typically the ApplicationContext); recovery and health checks need it.

Port and baud rate are auto-detected from the port the running device model declares (see [Supported Devices](#supported-devices-1) below for which models declare which). If a model doesn't declare that capability and no config was given, the corresponding read/flow/callback simply never produces a value — **it does not throw**.

---

```kotlin
data class SerialPortConfig(val path: String, val baudRate: Int)
```
Pass as the `config` parameter on any of the methods below to force a specific port/baud instead of auto-detecting it, e.g. `SerialPortConfig("/dev/ttyS3", 115200)`. Port selection is a per-call parameter, not something fixed once at construction — passing a different `config` to the next call is all that's needed to switch ports; there's no need to recreate `SerialManager` for that.

---

```kotlin
suspend fun readRfid(config: SerialPortConfig? = null, timeoutMs: Long = 10_000): String?
suspend fun readQr(config: SerialPortConfig? = null, timeoutMs: Long = 10_000): String?
```
Suspends for a single scan. Returns `null` if nothing arrives within `timeoutMs`.

```kotlin
lifecycleScope.launch {
    val uid = serialManager.readRfid()
    if (uid != null) {
        // card scanned
    }
}
```

> **📇 RFID UID format (read this before storing UIDs).** The returned value is the card's **full UID as an
> uppercase hex string** (e.g. `044C5331`, `536B652D020001`), most-significant-byte first. Convert it to
> decimal or any other format on your side if you need it, and store it as a **string**, not an integer.
>
> Leading zeros can be missing on some units. If you need byte-exact matching, **left-pad the hex to the
> card's full length**: 8 hex characters for 4-byte cards, 14 for 7-byte cards.

---

```kotlin
fun rfidFlow(config: SerialPortConfig? = null): SharedFlow<String>
fun qrFlow(config: SerialPortConfig? = null): SharedFlow<String>
```
Continuous stream of scans for as long as it's collected.

```kotlin
lifecycleScope.launch {
    serialManager.rfidFlow().collect { uid ->
        // new card scanned
    }
}
```

---

```kotlin
fun setRfidCallback(config: SerialPortConfig? = null, watchScope: CoroutineScope? = null, callback: ScanCallback?)
fun setQrCallback(config: SerialPortConfig? = null, watchScope: CoroutineScope? = null, callback: ScanCallback?)
```
Old-school listener: call `setRfidCallback`/`setQrCallback` to start observing, pass `callback = null` to stop and release it — same one-step shape `setOnClickListener(null)` has. Pass `watchScope` (e.g. `lifecycleScope`) to have the callback clear itself automatically once that scope completes, instead of having to clear it yourself.

```kotlin
serialManager.setRfidCallback(watchScope = lifecycleScope) { uid ->
    // new card scanned
}

// later, to stop observing manually (not needed if watchScope was passed):
serialManager.setRfidCallback(callback = null)
```

---

```kotlin
fun serialFlow(path: String, baudRate: Int): SharedFlow<String>
```
The generic counterpart to `rfidFlow`/`qrFlow` for an arbitrary serial device that isn't this model's declared RFID/QR port — e.g. a third peripheral, addressed directly by its path/baud.

---

### RFID details and number helpers

```kotlin
suspend fun readRfidScan(config: SerialPortConfig? = null, timeoutMs: Long = 10_000): RfidScan?
fun rfidScanFlow(config: SerialPortConfig? = null): SharedFlow<RfidScan>
fun setRfidScanCallback(config: SerialPortConfig? = null, watchScope: CoroutineScope? = null, callback: RfidScanCallback?)
```
`readRfid()`, `rfidFlow()` and `setRfidCallback()` still return the card ID as a hex string. Each of these does the same read and returns an `RfidScan` with more detail:

```kotlin
val scan = serialManager.readRfidScan()
scan?.uid        // "41257ED5", the same string readRfid() returns
scan?.rawHex     // every byte the reader sent for this read
scan?.port       // "/dev/ttyS3"
```

**Number helpers.** The same card can be printed or stored as different numbers. `RfidNumber` converts the SDK's hex ID:

| Function | Example |
|:--|:--|
| `toDecimal(hex)` | `41257ED5` → `1092976341` |
| `toDecimal(hex, digits)` | `0A1B2C3D`, 10 → `0169552957` |
| `fromDecimal(decimal)` | `1092976341` → `41257ED5` |
| `reverseBytes(hex)` | `41257ED5` → `D57E2541` |
| `padBytes(hex, bytes)` | `2AB3C4`, 4 → `002AB3C4` |
| `toWiegand26(hex)` | `41257ED5` → facility 37, card 32469 (`037,32469`) |

**Held cards repeat.** Some readers send a held card about once a second, and each repeat is a separate scan. The SDK doesn't filter them; apps that count taps should ignore the same ID seen again within a short window.

---

### Recovery & health (advanced)

For building your own diagnostics screen or isolating a specific failure mode.

```kotlin
suspend fun serialRecovery(path: String): Boolean
suspend fun qrRecovery(config: SerialPortConfig? = null): Boolean
suspend fun rfidRecovery(config: SerialPortConfig? = null): Boolean

suspend fun checkPortHealth(path: String): Boolean
suspend fun checkQrHealth(config: SerialPortConfig? = null): Boolean
suspend fun checkRfidHealth(config: SerialPortConfig? = null): Boolean
```
`serialRecovery` and `checkPortHealth` take the path of any serial port, e.g. `"/dev/ttyS3"`. The QR and RFID versions use the model's declared port, or the `config` you pass. All of them return `false` if the `SerialManager` was created without a `Context`.

`serialRecovery`/`qrRecovery`/`rfidRecovery` escalate through the SDK's recovery ladder (evicting whatever else is holding the port, then progressively resetting the USB topology if the port itself has gone dark) until the port comes back healthy or every tier has been tried. `checkPortHealth`/`checkQrHealth`/`checkRfidHealth` report whether a port is healthy right now, without attempting any recovery. Both need `context` to have been supplied at construction; they return `false` without it.

---

```kotlin
fun stop()
```
Clears both callbacks, closes every reader that's been opened so far, and cancels this instance's internal scope — the only way this instance's work stops. Also available as `close()`, so `SerialManager(...).use { ... }` works.

---

### Quick Example

All three access patterns, side by side:

```kotlin
class ScannerExampleActivity : AppCompatActivity() {

    private val serialManager = SerialManager(context = this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 1) Direct read — suspends until one scan arrives (or times out)
        lifecycleScope.launch {
            val uid = serialManager.readRfid()
            println("RFID once: $uid")
        }

        // 2) Continuous flow — keeps emitting every scan while collected
        lifecycleScope.launch {
            serialManager.rfidFlow().collect { uid ->
                println("RFID flow: $uid")
            }
        }

        // 3) Callback — clears itself once lifecycleScope completes
        serialManager.setRfidCallback(watchScope = lifecycleScope) { uid ->
            println("RFID callback: $uid")
        }

        // QR/barcode works exactly the same way:
        // serialManager.readQr(), serialManager.qrFlow(), serialManager.setQrCallback(...)
    }

    override fun onDestroy() {
        serialManager.stop() // clears callbacks and closes every open reader
        super.onDestroy()
    }
}
```

A complete working example is also in this repo's demo app: `ScannerActivity` (`:app` module, `com.lamasatech.samples` package), reachable from the "RFID / QR Sample" tile on the app's home screen. It exercises all three read patterns (one-shot, `Flow`, callback) for both RFID and QR, plus manual port/baud config.

---

## Supported Devices

| Model | Devices |
|:--|:--|
| **RK3576** | Any model containing `3576`, e.g. LT-ACCRK3576, LT-ACCRK3576-poe |
| **RK3566** | Zentron_5 |
| **S3568** | VersiV1s3568, VersiV2s3568, MuroDv1s3568, MuroDv2s3568, CanvasV2s3568, MuroM2-43-V3s3568, and any model containing `3568` |
| **Zentron** | rk3288, LT-Zentron8, LT-Zentron15, LD-AITemp |
| **Zentron21** | Zentron_21 |

The SDK auto-detects the device model at runtime. You do not need to specify the model manually.

---

## Support Matrix

The table below shows which functions are available on each device model. **Yes** = supported, **-** = not supported (will throw `NotSupportedMethodException`).

The **Zentron** column also covers **Zentron21**, with one difference: Zentron21 supports Network Guard (`netSetNetworkProtect`, `netGetNetworkProtectEnable`, `netGetNetworkProtectConfig`, `readNetworkProtectPolicy`) and the other Zentron models don't.

### Power

| Method | RK3576 | RK3566 | S3568 | Zentron |
|:--|:--:|:--:|:--:|:--:|
| `reboot` | Yes | Yes | Yes | Yes |
| `turnOff` | Yes | Yes | Yes | Yes |
| `scheduleReboot` | Yes | Yes | Yes | Yes |
| `setTurnOffOnAlarm` | Yes | Yes | Yes | Yes |
| `setAutoPowerOnOff` | Yes | Yes | Yes | Yes |
| `getAutoPowerSchedule` | Yes | Yes | - | Yes |

### Display & Brightness

| Method | RK3576 | RK3566 | S3568 | Zentron |
|:--|:--:|:--:|:--:|:--:|
| `setBrightness` | Yes | Yes | Yes | Yes |
| `getBrightness` | Yes | Yes | Yes | Yes |
| `setLcdBrightness` | Yes | - | Yes | - |
| `setRotation` | Yes | Yes | Yes | Yes |
| `setDisplayRotation` | Yes | Yes | Yes | Yes |
| `getDisplayRotation` | - | Yes | Yes | Yes |
| `setLcdBackLight` | Yes | - | Yes | Yes |
| `setEDPBackLight` | Yes | - | Yes | Yes |
| `setLcdBackLightEnable` | Yes | Yes | Yes | - |
| `getLcdBackLightEnable` | Yes | Yes | Yes | Yes |
| `setTimeOut` | Yes | Yes | Yes | Yes |
| `getTimeOut` | Yes | Yes | Yes | Yes |
| `setScreenOutputs` | Yes | Yes | Yes | - |
| `isScreenBlanked` | Yes | Yes | Yes | - |

### LED

| Method | RK3576 | RK3566 | S3568 | Zentron |
|:--|:--:|:--:|:--:|:--:|
| `toggleRedLight` | Yes | Yes | Yes | Yes |
| `toggleWhiteLight` | Yes | Yes | Yes | Yes |
| `turnOnGreenLight` | Yes | Yes | Yes | Yes |
| `turnOnRedLight` | Yes | Yes | Yes | Yes |
| `turnOnWhiteLight` | Yes | Yes | Yes | Yes |
| `turnOffLight` | Yes | Yes | Yes | Yes |
| `getSupportedLightColors` | Yes | Yes | Yes | Yes |
| `turnOnLight` | Yes | Yes | Yes | Yes |
| `setLightChannel` | Yes | Yes | Yes | Yes |

### System UI

| Method | RK3576 | RK3566 | S3568 | Zentron |
|:--|:--:|:--:|:--:|:--:|
| `setStatusBar` | Yes | Yes | Yes | Yes |
| `setStatusBarDrag` | Yes | Yes | Yes | Yes |
| `setNavigationBar` | Yes | Yes | Yes | Yes |
| `setGestureBar` | Yes | Yes | Yes | Yes |
| `hideStatusBarAndDisableGestureBar` | Yes | Yes | Yes | Yes |
| `showStatusBarAndEnableGestureBar` | Yes | Yes | Yes | Yes |

### GPIO & Relay

| Method | RK3576 | RK3566 | S3568 | Zentron |
|:--|:--:|:--:|:--:|:--:|
| `getIOPortStatus` | Yes | Yes | Yes | Yes |
| `getGpioDirection` | Yes | Yes | Yes | Yes |
| `setGpioDirection` | Yes | Yes | Yes | Yes |
| `setRelayIoMode` | Yes | Yes | Yes | Yes |
| `getRelayIoMode` | Yes | Yes | Yes | - |
| `setRelayIoValue` | Yes | Yes | Yes | Yes |
| `getRelayIoValue` | Yes | Yes | Yes | Yes |
| `applyOpenRelay` | Yes | Yes | Yes | Yes |
| `applyCloseRelay` | Yes | Yes | Yes | Yes |

### Package Management

| Method | RK3576 | RK3566 | S3568 | Zentron |
|:--|:--:|:--:|:--:|:--:|
| `silentInstall` | Yes | Yes | Yes | Yes |
| `silentUninstall` | Yes | Yes | Yes | Yes |
| `setAllowUninstall` | Yes | Yes | Yes | Yes |

### Launcher & Boot App

| Method | RK3576 | RK3566 | S3568 | Zentron |
|:--|:--:|:--:|:--:|:--:|
| `setDefaultLauncher` | Yes | Yes | Yes | Yes |
| `getDefaultLauncher` | Yes | Yes | Yes | Yes |
| `setSystemBootApp` | Yes | Yes | Yes | - |
| `getSystemBootApp` | - | - | Yes | - |
| `setDaemonsActivity` | Yes | Yes | Yes | - |
| `getDaemonsActivity` | Yes | - | Yes | - |
| `isDaemonsActivityVerifiable` | Yes | Yes | Yes | Yes |

### Network

| Method | RK3576 | RK3566 | S3568 | Zentron |
|:--|:--:|:--:|:--:|:--:|
| `netGetCurrentNetType` | Yes | Yes | Yes | Yes |
| `netGetMacAddress` | Yes | Yes | Yes | Yes |
| `netSetNetWork` | Yes | Yes | Yes | Yes |
| `netGetNetWork` | Yes | Yes | Yes | Yes |
| `netSetNetWorkModel` | Yes | Yes | Yes | Yes |
| `netGetNetWorkModel` | Yes | Yes | Yes | Yes |
| `netGetWifiRssi` | Yes | Yes | Yes | Yes |
| `netSetWifiAp` | Yes | Yes | Yes | Yes |
| `netGetWifiAp` | Yes | Yes | Yes | Yes |
| `netSetWifiConnect` | Yes | Yes | Yes | Yes |
| `netGetNetWorkInf` | Yes | Yes | Yes | Yes |
| `netGetImeiNumber` | Yes | Yes | Yes | Yes |
| `netGetIccidNumber` | Yes | Yes | Yes | Yes |
| `netGetImsiNumber` | Yes | Yes | Yes | Yes |
| `setMobileDataEnabled` | Yes | Yes | Yes | Yes |
| `netSetNetworkProtect` | Yes | - | Yes | - |
| `netGetNetworkProtectEnable` | Yes | - | Yes | - |
| `netGetNetworkProtectConfig` | Yes | - | Yes | - |
| `readNetworkProtectPolicy` | Yes | - | Yes | - |
| `netSetNetworkPriority` | - | - | Yes | - |
| `netGetNetworkPriority` | Yes | Yes | Yes | Yes |
| `netSetNetworkMultiEnable` | Yes | Yes | Yes | Yes |
| `netGetNetworkMultiEnable` | Yes | Yes | Yes | Yes |

### Ethernet

| Method | RK3576 | RK3566 | S3568 | Zentron |
|:--|:--:|:--:|:--:|:--:|
| `setEthernetState` | Yes | Yes | Yes | Yes |
| `getEthernetState` | Yes | Yes | Yes | Yes |
| `getEthIPAddress` | Yes | Yes | Yes | Yes |
| `getEthMacAddress` | Yes | Yes | Yes | Yes |
| `setEthIPAddress` | Yes | Yes | Yes | Yes |
| `setTimeFromNetwork` | Yes | Yes | Yes | Yes |

### USB, Storage & Misc

| Method | RK3576 | RK3566 | S3568 | Zentron |
|:--|:--:|:--:|:--:|:--:|
| `setUsbPower` | Yes | Yes | Yes | Yes |
| `getSDCardPath` | Yes | Yes | Yes | Yes |
| `setFanOnOff` | - | - | Yes | Yes |
| `removeUnusedSharedLibraries` | Yes | Yes | Yes | Yes |
| `getTotalCacheBytes` | Yes | Yes | Yes | Yes |
| `trimCaches` | Yes | Yes | Yes | Yes |

### Screenshot

| Method | RK3576 | RK3566 | S3568 | Zentron |
|:--|:--:|:--:|:--:|:--:|
| `getScreenShot` | Yes | Yes | Yes | Yes |
| `getScreenShotBitmap` | Yes | Yes | Yes | Yes |

### Logs

| Method | RK3576 | RK3566 | S3568 | Zentron |
|:--|:--:|:--:|:--:|:--:|
| `pullSystemLogs` | Yes | Yes | Yes | Yes |

### Firmware & System

| Method | RK3576 | RK3566 | S3568 | Zentron |
|:--|:--:|:--:|:--:|:--:|
| `updateFirmware` | Yes | Yes | Yes | - |
| `setTimeZone` | Yes | Yes | Yes | Yes |
| `getNtpServer` | Yes | Yes | Yes | Yes |
| `setNtpServer` | Yes | Yes | Yes | Yes |
| `setVolume` | Yes | Yes | Yes | Yes |

### System Settings

| Method | RK3576 | RK3566 | S3568 | Zentron |
|:--|:--:|:--:|:--:|:--:|
| `sysSettingPut/Get` | Yes | Yes | Yes | Yes |
| `secureSettingPut/Get` | Yes | Yes | Yes | Yes |
| `globalSettingPut/Get` | Yes | Yes | Yes | Yes |
| `grantAccessibilityPermission` | Yes | Yes | Yes | Yes |

### Supported Devices

Every supported model and the RFID/QR serial port `SerialManager` auto-detects for it. `-` means that model declares no such port — the corresponding read/flow/callback never produces a value; it does **not** throw `NotSupportedMethodException` like the tables above. Any of these can still be forced manually by passing a `SerialPortConfig` as the `config` parameter.

| Model | Device names (`Build.MODEL`) | RFID (`readRfid`/`rfidFlow`/`setRfidCallback`) | QR (`readQr`/`qrFlow`/`setQrCallback`) |
|:--|:--|:--|:--|
| Zentron | `rk3288`, `LT-Zentron8`, `LT-Zentron15`, `LD-AITemp`, `rk3288_tdx` | `/dev/ttyS1` @ 9600 | `/dev/ttyACM0` @ 9600 |
| Zentron21 | `Zentron_21` | `/dev/ttyS3` @ 9600 | `/dev/ttyACM0` @ 9600 |
| S3568 | `VersiV1s3568`, `VersiV2s3568`, `MuroDv1s3568`, `MuroDv2s3568`, `CanvasV2s3568`, `MuroM2-43-V3s3568`, and any model containing `3568` | - | - |
| RK3566 | `Zentron_5` | `/dev/ttyS3` @ 9600 | `/dev/ttyUSB0` @ 115200 |
| RK3576 | Any model containing `3576`, e.g. `LT-ACCRK3576`, `LT-ACCRK3576-poe` | `/dev/ttyS3` @ 9600 | `/dev/ttyACM0` @ 9600 |

---

## Error Handling

Some functions are not available on every device model. These will throw `NotSupportedMethodException`. Always handle this:

```kotlin
// Option 1: Check feature support
if (Model.isSupportLed) {
    device.turnOnLight(LedColor.GREEN)
}

// Option 2: Catch the exception
try {
    device.setFanOnOff(1)
} catch (e: NotSupportedMethodException) {
    Log.w("KioskSDK", "Not supported on this device")
}
```

---

## Error Codes

Functions that return `Int` use these standard error codes:

| Code | Name | Description |
|:--|:--|:--|
| `0` | RET_API_OK | Success |
| `-1` | RET_API_ERR_NG | Failure / not supported |
| `-2` | RET_API_ERR_PARA | Wrong parameter |
| `-3` | RET_API_ERR_FILE_EXISTS | File does not exist |
| `-4` | RET_API_ERR_PERMISSION_DENIED | Permission denied |
| `-5` | RET_API_ERR_EXCEPTION | Exception thrown |
| `-6` | RET_API_ERR_PROPERTIES_EXISTS | Property does not exist |
| `-7` | RET_API_ERR_METHOD | Method does not exist |

---

## ProGuard

If your app enables code minification, add to `proguard-rules.pro`:

```proguard
-keep class com.lamasatech.kioskhardware.** { *; }
-keep class com.topjohnwu.superuser.** { *; }
-dontwarn kotlinx.parcelize.Parcelize
```

---

## Troubleshooting

| Issue | Solution |
|:--|:--|
| **"Not supported device" on init** | Verify the device is a supported Lamasa kiosk. Log `android.os.Build.MODEL` to check. |
| **System settings methods fail** | The Lamasa Enterprise Agent app must be installed on the device (pre-installed on Lamasa kiosks). |
| **WiFi methods need permissions** | Request `ACCESS_FINE_LOCATION` at runtime on Android 6.0+. |
| **IMEI/ICCID returns null** | Request `READ_PHONE_STATE` at runtime. |
| **Reboot/timezone fails** | These require root access, available on Lamasa kiosk devices. |
| **AAR not found at build time** | Verify the AAR is in `app/libs/` and the path in `implementation(files(...))` is correct. |
