# Day-1 Setup (Windows)

Do these in order. Steps 1 and 4 can run in parallel (downloads take a while).

## 1. Install Android Studio (official source)

- Download: https://developer.android.com/studio
- Run the installer, accept defaults. First launch downloads the Android SDK (~10 GB) — needs disk space and a decent connection. Let it finish.

## 2. Create the project

- **New Project → "Empty Activity"** (the Jetpack Compose template).
- Name: `NightWalk`
- Package name: `com.nightwalk`
- Build language: **Kotlin DSL** (default)
- Minimum SDK: **API 26** (Android 8.0)
- Finish → wait for Gradle sync to complete (first sync downloads more files).

## 3. Prepare your phone

- Settings → About phone → tap **Build number** 7 times → Developer options ON → **USB debugging ON**.
- Connect the phone by USB cable → tap **Allow** on the "Allow USB debugging?" prompt.
- (After the first install) Settings → Apps → Night Walk → Battery → **Unrestricted**. OEMs kill background apps otherwise.

## 4. AWS signup — Free plan (no card for most new users)

- Go to: https://aws.amazon.com/start-here/ → sign up for the **Free plan** (up to $200 Free Tier credits, 6 months).
- If AWS demands a card anyway → **stop and tell me** (fallbacks: 8-hour sandbox, or ask the organisers for credits).
- After login: top-right region selector → **Asia Pacific (Mumbai) ap-south-1**.

## 5. GitHub repo

- Create a **public** repo named `nightwalk` at https://github.com/new
- Push after the first successful build (Android Studio: VCS → Share Project on GitHub, or push from terminal).
- **Never commit AWS keys or `.env` files** — `.gitignore` already blocks them.

## 6. Add the alarm prototype and test it

Follow [PROTOTYPE.md](../prototype/PROTOTYPE.md). Goal for today: the test alarm appears **over the lock screen** on your phone.

## 7. Bonus (today, if time)

- AWS Builder Center student verification (needed for fast-track interview eligibility): https://www.wemakedevs.org/aws/winter
