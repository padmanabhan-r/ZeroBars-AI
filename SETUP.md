# Set up and run ZeroBars AI

Three ways to run it, quickest first. Each step says what you should see, so you know it worked.

| Way | Time | What works |
|---|---|---|
| [A. Install from Google Play](#a-install-from-google-play) | 2 min | Everything |
| [B. Build from source, no Firebase](#b-build-from-source-no-firebase) | 10 min | Everything that runs in code: triage (keyword matcher), SOS, the offline map, the safety guides, manuals search, the sea pack. No AI answers. |
| [C. Build from source with your own Firebase project](#c-build-with-your-own-firebase-project) | 25 min | Everything: Gemini Nano on the phone and Gemini in the cloud through Firebase AI Logic |

## What you need

- **A phone with Android 8.0 or newer**, with USB debugging on (Settings › About phone › tap Build number 7 times,
  then Settings › Developer options › USB debugging).
- **For answers with no signal:** a phone with Gemini Nano, from [Google's device list](https://developers.google.com/ml-kit/genai#device-support)
  (for example Pixel 9 or newer, Galaxy S25 or newer, OnePlus 13). Other phones get every answer online.
- **To build:** [Android Studio](https://developer.android.com/studio) (it brings the JDK and the Android SDK), or
  JDK 17+ and the Android SDK command-line tools with platform 37.2. About 6 GB of disk for the SDK and Gradle.

## A. Install from Google Play

Open [ZeroBars AI on Google Play](https://play.google.com/store/apps/details?id=site.hammerlimbo.zerobars) on the
phone and install it. Each time it opens, the app checks for Gemini Nano and downloads it if the phone supports it
(Wi-Fi, a few minutes). On a brand-new phone Android may still be fetching the model; the app then says the on-device
AI is still setting up, and switches to it by itself once it's there. Then try [the checks below](#try-it).

## B. Build from source, no Firebase

```bash
git clone https://github.com/padmanabhan-r/ZeroBars-AI.git
cd ZeroBars-AI
```

**Tell Gradle where Java and the Android SDK are.** Opening the folder in Android Studio does both. From a
terminal instead:

```bash
# macOS, with Android Studio installed
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
echo "sdk.dir=$HOME/Library/Android/sdk" > local.properties

# Linux: JAVA_HOME is your JDK 17+; the SDK is usually ~/Android/Sdk
echo "sdk.dir=$HOME/Android/Sdk" > local.properties

# Windows: put one line in local.properties, with forward slashes, for example
#   sdk.dir=C:/Users/<you>/AppData/Local/Android/Sdk
```

Without this, the first command stops with `SDK location not found`.

**Build, test and install** (phone plugged in and unlocked; tap Allow on the USB debugging prompt):

```bash
./gradlew :app:testDebugUnitTest   # 115 JVM tests, no model calls: BUILD SUCCESSFUL (store-screenshot renders and live-network tests are skipped unless asked for)
./gradlew :app:installDebug        # builds and installs ZeroBars AI on the phone
```

Open ZeroBars AI on the phone. The top of each mode says **"AI is not set up in this build"**: that is expected
without Firebase. Triage, SOS, the map, the guides and manuals work. For AI answers, go on to C.

## C. Build with your own Firebase project

Do B first (clone, Java and SDK). Then:

1. **Create a Firebase project** at [console.firebase.google.com](https://console.firebase.google.com) (the free
   Spark plan is enough).
2. **Turn on Firebase AI Logic:** Build › AI Logic › Get started › **Gemini Developer API**.
3. **Register the Android app:** Project settings › Your apps › Add app › Android, package name
   `site.hammerlimbo.zerobars`. Download **`google-services.json`** and put it in `app/`. It is gitignored; never
   commit it.
4. **Register App Check:** Build › App Check › Apps › the Android app › **Play Integrity** › Save. Debug builds use
   App Check's debug provider instead, which needs one more step after the first run (step 6).
5. **Install the build:**
   ```bash
   ./gradlew :app:installDebug
   ```
   On a Mac you can instead run `sh phone.sh build`: it builds the release-speed test build, installs it on every
   phone plugged in, starts it, and copies the phone's App Check debug secret to the clipboard if it is needed.
6. **Allow the phone's debug secret** (once per phone and install). Open the app, then read the secret from the
   phone's log:
   ```bash
   adb logcat -d | grep -i "debug secret"
   ```
   In the console: App Check › Apps › the Android app › ⋮ › **Manage debug tokens** › Add, paste the secret, Save.
   Debug tokens are secrets: never commit or share them.
7. **Restart the app.** Open the menu (☰, top left) › **Developer details**. It should show **App Check: Passed (debug provider)**, and on a Gemini Nano phone
   **On-device model: AI ready on this phone** (the first download can take a few minutes on Wi-Fi).
8. **Optional: enforce App Check** for Firebase AI Logic (App Check › APIs › Firebase AI Logic › Enforce), so only
   your app can call your project.

### Optional settings

| Setting | Where | For |
|---|---|---|
| `tavily.key=...` | `local.properties`, or `TAVILY_API_KEY` in the environment | Web search for online assistant answers. Without it the assistant has no search tool. |
| `ZEROBARS_SIGNING=/path/to/signing.properties` | Environment | A signed release build (`./gradlew :app:bundleRelease`). The file holds `storeFile`, `storePassword`, `keyAlias`, `keyPassword`. Without it, release builds are unsigned. Release builds use Play Integrity, so the cloud half works only when installed from Google Play. |

## Try it

1. **Assistant:** tap a starter, such as "How do I cook rice on a camp stove?". The marker under the answer says
   where it was made: "On this phone" or "Checked online".
2. **No signal:** turn on airplane mode and ask again. On a Gemini Nano phone it still answers, "On this phone".
3. **Trail:** Start triage, describe a twisted ankle, answer the questions, then Draft SOS.
4. **Back in range:** turn airplane mode off. Answers marked "Will re-check online" are answered again by the
   cloud, with a notification.
5. **Other modes:** open the menu at the top left for Flight, Disaster and Field work.

## If something goes wrong

| You see | Do this |
|---|---|
| `SDK location not found` | Create `local.properties` with `sdk.dir=...` (step B), or set `ANDROID_HOME`. |
| `Unsupported class file major version` or a JDK error | Point `JAVA_HOME` at JDK 17 or newer (Android Studio's bundled JDK works). |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | A copy signed with another key (for example from Google Play) is on the phone. Uninstall it first: `adb uninstall site.hammerlimbo.zerobars`. |
| "AI is not set up in this build" | `app/google-services.json` is missing. Do section C. |
| Menu › Developer details: **App Check: Refused … App attestation failed** | Debug build: add the phone's debug secret (step 6). Play build: install it from Google Play, and update the Play Store and Google Play services. |
| "No on-device AI on this phone: answers come online" | The phone is not on Google's Gemini Nano list. Everything still works, online. |
| "On-device AI is still setting up on this phone" | Android AICore is on the phone but hasn't fetched Gemini Nano yet (common on a new phone). Keep it on Wi-Fi and charging, update Android AICore from Google Play, restart once, then reopen the app. |
| "Turn on Android AICore for AI on this phone" | AICore is installed but disabled. Tap **Turn on** on that line, then **Enable** in the settings page it opens. |
| On-device model stuck downloading | Stay on Wi-Fi with the app open; AICore downloads the model in the background. |
