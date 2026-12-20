# Night Walk 🌙

A late-commute safety check-in app for the **WeMakeDevs × AWS Winter Hacks** (17–20 Dec 2026).

**The idea:** You tell Night Walk *"Home in 30/45/60 min"*. At the deadline, a loud alarm asks if you're home. If you don't confirm, AWS alerts your contacts one by one — voice call + SMS with a live location link — until someone taps **"I've got this"**.

> ⚠️ Night Walk is a check-in aid, **not a guarantee of safety**. In an emergency, always call **112** first. The app has a prominent Call 112 button at all times.

## How it works

1. Traveller starts a trip (30/45/60 min) and picks emergency contacts.
2. The app uploads location periodically **only during the trip**, and registers the trip + deadline with AWS.
3. At the deadline, a loud lock-screen alarm asks *"Are you home?"*
4. **"I'm home"** → trip ends, data deleted. **"+15 min"** → deadline extended. **"Help now"** → instant escalation.
5. No response → AWS (EventBridge Scheduler) fires the escalation chain: voice call + SMS to contact 1, then contact 2 after 2 min, and so on — **even if the traveller's phone is dead**.
6. Each contact gets an expiring, hard-to-guess link showing the traveller's last known location + its timestamp, with an **"I've got this"** button that stops the chain.

## Architecture (AWS region: ap-south-1 Mumbai)

- **Android app** — Kotlin, Jetpack Compose, foreground service, `AlarmManager.setAlarmClock()`, full-screen intent over lock screen.
- **API Gateway → Lambda** — trip create / extend / confirm / location update / escalate / contact ack.
- **DynamoDB** — trip state; TTL auto-deletes trip + location data 24h after the trip ends.
- **EventBridge Scheduler** — one-time trigger at the deadline; chains contact alerts every 2 min (14M free invocations/month).
- **S3 static website** — contact web page (last known location, timestamp, "I've got this"), 256-bit token links.
- **Alerts** — Twilio trial (voice call is the primary alert path, SMS best-effort; verified numbers only).

## Security

- No AWS keys in the app or in Git — IAM roles only, least-privilege per Lambda.
- Contact links: 256-bit random tokens, validated server-side, trip data auto-deleted 24h after the deadline.
- Minimal location data: uploaded only during an active trip, auto-deleted via TTL.
- Contacts consent before receiving alerts. Input validated server-side.

## Setup

See [docs/SETUP.md](docs/SETUP.md).

## AI disclosure (per Winter Hacks rules)

Built with AI assistance, disclosed openly:
- An AI coding assistant scaffolded and debugged the AWS backend (Lambda, EventBridge Scheduler, Twilio) and much of the Android code, under the developer's direction and review.
- Google Gemini (Android Studio) was used for IDE-level fixes: exact-alarm permissions, coroutine/threading corrections, and Android 14 foreground-service compliance.
- All architecture, security, and product decisions were made by the developer with the assistant.

## Team

Solo build · Winter Hacks 2026
