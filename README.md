<div align="center">

# 🌙 Night Walk

### *"Text me when you're home" fails the moment your phone dies. Night Walk doesn't.*

A late-commute safety net that runs **in the cloud**. Start a "Home in 30 / 45 / 60 min" timer with one tap. Miss your deadline and **AWS phones your trusted contacts, one by one, until someone says "I've got this."**

[![AWS](https://img.shields.io/badge/Built%20on-AWS-FF9900?logo=amazonaws&logoColor=white)](#-aws-services-used)
[![Android](https://img.shields.io/badge/App-Kotlin%20%2B%20Jetpack%20Compose-3DDC84?logo=android&logoColor=white)](#-tech-stack)
[![Python](https://img.shields.io/badge/Lambda-Python%203.12-3776AB?logo=python&logoColor=white)](#-tech-stack)
[![Hackathon](https://img.shields.io/badge/WeMakeDevs%20×%20AWS-Winter%20Hacks%202026-6C5CE7)](https://www.wemakedevs.org/aws/winter)
[![Cost](https://img.shields.io/badge/AWS%20cost-%E2%82%B90%20(Free%20Tier)-brightgreen)](#-aws-services-used)

**[🎥 Demo Video](YOUR_YOUTUBE_LINK_HERE)** · **[🌐 Landing Page](YOUR_LANDING_PAGE_LINK_HERE)** · **[🏗️ Architecture](#-architecture)** · **[⚙️ Run It Yourself](#-getting-started-step-by-step)**

</div>

---

## 📖 Table of Contents

1. [About the Builder](#-about-the-builder)
2. [The Problem](#-the-problem)
3. [Who Is Night Walk For?](#-who-is-night-walk-for)
4. [How Night Walk Works](#-how-night-walk-works)
5. [Key Features](#-key-features)
6. [Architecture](#-architecture)
7. [AWS Services Used](#-aws-services-used)
8. [Tech Stack](#-tech-stack)
9. [Project Structure](#-project-structure)
10. [Getting Started (Step by Step)](#-getting-started-step-by-step)
11. [API Reference](#-api-reference)
12. [Security & Privacy](#-security--privacy)
13. [Honest Scope & Limitations](#-honest-scope--limitations)
14. [Future Work](#-future-work)
15. [AI Disclosure & Credits](#-ai-disclosure--credits)

---

## 👋 About the Builder

Hi, I'm **Lakshmi Vallabh**, a solo participant at **WeMakeDevs × AWS Winter Hacks 2026**.

Winter means early sunsets and late commutes, and many people walk home in the dark while someone, somewhere, waits for a message that may never come. I built Night Walk to make that wait less frightening with one idea: **a safety net that doesn't depend on the phone that might be dead.**

📬 **Connect with me:** [LinkedIn](https://www.linkedin.com/in/lakshmi-vallabh-d-50a86636a/) · [GitHub](https://github.com/lakshmivallabh25)

---

## 😟 The Problem

It's 10:40 PM. Someone is walking from a metro station, bus stop, or cab drop-off to their front door: ten to twenty-five minutes through half-lit lanes. This happens to millions of people every day, including students leaving late labs, women commuting home from night shifts, interns on odd hours, and anyone new to a city.

Meanwhile, someone at home is waiting: a parent, a roommate, a hostel warden. They said the usual thing: *"Text me when you reach."*

### Why that isn't a safety plan

It only works if **everything goes right**. Here is what really happens:

| What happens to the traveller | What the person at home sees |
|---|---|
| She gets home exhausted and falls asleep without texting. | Silence. |
| Her phone dies in the last ten minutes of the walk. | Silence. Calls go to voicemail. |
| She passes through a lift, underpass, or dead-signal lane. | Silence. One grey tick. |
| She is genuinely in trouble and can't use her phone. | **The exact same silence.** |

> **The core problem:** a forgotten text, a dead battery, and a real emergency all look **identical** to the person waiting. They can't tell "she's fine, just asleep" from "something is wrong," so they do the only thing they can: **wait and hope.**

### Why existing apps don't fix it

Most check-in and safety apps share one hidden weakness: **their logic lives on the traveller's phone.**

- A timer running on the phone **stops when the phone dies.**
- An SOS button **needs a press**, impossible if the person is hurt, scared, or has lost the phone.
- Live location sharing **needs someone watching a map.** Nobody does at 11 PM.
- A WhatsApp message or push notification **won't wake a sleeping person** and needs data to arrive.

> **The gap:** nothing today notices that you *didn't* arrive and then acts on it by itself, without relying on your phone. That is what Night Walk builds.

---

## 🎯 Who Is Night Walk For?

| | The Traveller 🚶 | The Trusted Contact 💛 |
|---|---|---|
| **Who** | Students, night-shift workers, interns, people new to a city, anyone commuting at odd hours | Parents, roommates, hostel mates, close friends and siblings |
| **Situation** | Walking the last mile alone after dark | Waiting at home, often asleep |
| **What they need** | One tap to start, no typing in the street, protection that works even if they forget about the app | A clear signal when something is actually wrong, and the last known location, with no guessing |
| **What Night Walk asks of them** | Set up once: home and up to 3 trusted contacts | Pick up a phone call and tap one button. **No app, no account.** |

---

## 💡 How Night Walk Works

Night Walk turns "text me when you're home" into **a deadline the cloud enforces.**

| | Move | What it means |
|---|---|---|
| **1** | **Promise a time** | Tap **30, 45 or 60 min** as you leave. |
| **2** | **Confirm, or stay silent** | Reach home and tap **I'M HOME SAFE** and nothing else happens. Miss it and the alarm asks you **twice** before anyone is disturbed. |
| **3** | **The cloud takes over** | AWS calls your contacts **one by one**, even if your phone is dead, until someone says **"I'VE GOT THIS."** If nobody does, your dial pad opens with **112** ready. |

**The traveller:** sets up home and contacts once (typed in by you, never scraped), starts a trip with one tap, and walks. At the deadline a full-screen alarm appears over the lock screen with four choices: **I'M HOME SAFE**, **+15 min**, **Help now**, or **Call Emergency 112**.

**The contact:** their phone rings with a spoken alert and they receive an SMS with a secure link. The link opens a simple page with the traveller's **last known street, a map pin, and the exact time** of that location. One tap on **I'VE GOT THIS** stops the calls and tells everyone a human is now handling it.

### 🧭 A real-world example

> **Priya** finishes a late shift at 10:30 PM and taps **"Home in 45."** Her mom and roommate are saved as contacts.
>
> **11:15 PM, a normal night:** a loud alarm lights up her lock screen. She taps **I'M HOME SAFE**. The trip ends, her data is deleted, and nobody is disturbed.
>
> **11:15 PM, a bad night:** her phone died at 11:00, so nobody answers the alarm.
> - **11:15**: AWS **phones Mom** with a spoken alert and sends an SMS.
> - Mom is asleep and doesn't pick up. **11:17**: AWS **phones the roommate.**
> - The roommate answers, opens the link, sees Priya's **last known street, map pin and time**, and taps **I'VE GOT THIS.**
> - The calls stop. Someone is now acting.
>
> **Nobody had to guess. Nobody had to wait and hope.**

### The difference

| | "Text me when you're home" | **With Night Walk** |
|---|---|---|
| Who notices you're missing? | Only someone who happens to be worrying | **The system, automatically** |
| Works if your phone dies? | ❌ | ✅ The cloud runs it |
| Works if you can't press anything? | ❌ | ✅ Silence triggers it |
| Wakes a sleeping contact? | ❌ A message is easy to ignore | ✅ A real phone call rings |
| Contact knows where you were? | ❌ | ✅ Street, map pin, timestamp |
| Who confirms someone is acting? | ❌ Nobody | ✅ "I'VE GOT THIS" |

---

## ✨ Key Features

### ☁️ 1. Cloud-based escalation: it works when your phone doesn't

Once a trip starts, the deadline lives in **AWS**, not on your phone. If you never confirm, **Amazon EventBridge Scheduler wakes an AWS Lambda function by itself** and escalation begins. A dead battery, a killed app, lost signal, or a switched-off phone changes nothing.

### 🔁 2. Automatic call escalation: if one contact doesn't answer, we call the next

Escalation is a **chain**, not a single call:

```text
Deadline missed
   └─► 📞 Call + SMS → Contact 1
          └─ no response? wait 2 min
                └─► 📞 Call + SMS → Contact 2
                       └─ no response? wait 2 min
                             └─► 📞 Call + SMS → Contact 3
                                    └─ nobody responds? → 🆘 112 fallback
```

- **A failed call is retried** up to **3 times, 30 seconds apart**, so one network hiccup never breaks the chain.
- **The chain stops the moment** a contact taps **I'VE GOT THIS** or you confirm you're home.
- **Every step is logged in CloudWatch**, so you can see exactly who was notified and when.

### 🆘 3. 112 fallback: the dial pad opens, ready to call

If the sequence runs and **no trusted contact responds**, the app **automatically opens the phone's dial pad with `112` already entered.** One tap on the call button reaches emergency services.

> Android doesn't allow apps to place emergency calls silently, so the final tap is yours. That is deliberate: it prevents accidental calls and keeps a human in control. A **Call Emergency 112** button is also on the alarm screen at all times.

### ✅ 4. Double confirmation: we ask twice before alarming anyone

A false alarm frightens your family and erodes their trust, so Night Walk **never escalates after a single missed prompt.**

| Step | What happens |
|---|---|
| **Check 1 of 2** | Full-screen alarm: *"Are you home safe?"* with a countdown (about 60 seconds by default). |
| **Check 2 of 2** | If unanswered, a *"Final Safety Check"* appears and your deadline is **extended by 2 minutes** so the cloud doesn't fire mid-check. |
| **Escalation** | Only if **both** checks go unanswered are contacts called. |

A phone in a pocket or a noisy bus shouldn't wake your mother at midnight, so you get two chances to answer.

### 🔋📶 5. Built for low battery and weak networks

| Concern | How Night Walk handles it |
|---|---|
| **Battery** | Nothing runs when you're not on a trip. During a trip, one lightweight foreground service updates location about **every 3 minutes** (and only after you move roughly 50 m). The alarm uses Android's **exact-alarm API** (`setAlarmClock`), which can fire even in battery-saving Doze mode. |
| **Phone dies** | Escalation runs in AWS, so it still fires. |
| **Weak or no signal** | The cloud already holds your last known location, so contacts can see it even after you go offline. If "I'M HOME SAFE" can't reach the server, the app **saves the confirmation on the phone** rather than losing it. |
| **Awareness** | The app reads battery level and connection type (Wi-Fi / cellular / none) when a trip starts. |

### 🧩 More features

| | Feature | What it does |
|---|---|---|
| 👆 | **One-tap trips** | 30 / 45 / 60 min presets, plus a 1-minute test mode for demos. |
| 🔔 | **Lock-screen alarm** | Turns the screen on and sounds at full volume over the lock screen. |
| 📞 | **Real voice calls** | An actual phone call (Twilio) with a spoken alert, plus SMS. A ringing phone wakes a sleeping roommate; a WhatsApp ping doesn't. |
| 🔗 | **Expiring contact link** | Secure random token, valid only for that trip. Shows last known location, map pin and timestamp. |
| ⏱️ | **+15 min / Help now** | Running late? Extend. In danger? Escalate instantly. |

---

## 🏗️ Architecture

```mermaid
flowchart TD
    A["📱 Android App<br/>Kotlin + Jetpack Compose"] -->|HTTPS JSON| B["Amazon API Gateway<br/>(HTTP API)"]
    B --> C["⚙️ AWS Lambda<br/>Python 3.12"]
    C <--> D[("Amazon DynamoDB<br/>trips table<br/>TTL = 24h auto-delete")]
    C -->|"schedules next step"| E["⏰ Amazon EventBridge Scheduler<br/>deadline → contact 1 → +2 min → contact 2 …"]
    E -->|"re-invokes"| C
    C -->|"voice call + SMS"| F["☎️ Twilio"]
    F --> G["👥 Trusted Contacts"]
    G -->|"opens expiring link"| H["🪣 Amazon S3<br/>static contact page"]
    H -->|"I'VE GOT THIS"| B
    C -.->|"logs"| I["📊 Amazon CloudWatch"]
```

**The key design choice is a self-rescheduling chain.** When you start a trip, Lambda saves it in DynamoDB and creates a one-time EventBridge schedule for your deadline. When that schedule fires, Lambda calls Contact 1, then schedules *itself* again two minutes later for Contact 2, and so on. Nothing waits on your phone, and no server sits idle between steps.

Each trip ends in one of three states, after which a 24-hour TTL deletes everything:

| Status | Meaning |
|---|---|
| `ended` | You confirmed you're home. |
| `acked` | A contact tapped "I'VE GOT THIS". |
| `exhausted` | Every contact was called with no acknowledgement. |

---

## ☁️ AWS Services Used

Everything runs in **`ap-south-1` (Mumbai)** and fits inside the **AWS Free Tier**, so the monthly cost is ₹0.

| Service | Role in Night Walk | Free Tier |
|---|---|---|
| **Amazon API Gateway** (HTTP API) | Public HTTPS entry point for the app and contact page | 1M requests / month |
| **AWS Lambda** (Python 3.12) | All backend logic in a single function | 1M invocations / month |
| **Amazon DynamoDB** | Stores trips; TTL auto-deletes data; index on `token` for link lookup | 25 GB storage |
| **Amazon EventBridge Scheduler** | The "cloud alarm clock": fires at the deadline and chains each contact | 14M invocations / month |
| **Amazon S3** | Hosts the static contact page | 5 GB storage |
| **Amazon CloudWatch** | Logs, with visible proof of each `notified:` step | Free-tier logs |
| **AWS IAM + AWS CLI** | Least-privilege roles and deployment | Free |

**Non-AWS:** [Twilio](https://www.twilio.com/) trial (75 voice minutes + 100 SMS, no card) places the calls and texts.

---

## 🧰 Tech Stack

| Layer | Technology |
|---|---|
| **Mobile app** | Kotlin, Jetpack Compose, Android 12/13+ (`AlarmManager.setAlarmClock`, full-screen intent, foreground location service) |
| **Backend** | AWS Lambda, Python 3.12 (`boto3` + standard library only) |
| **Database** | Amazon DynamoDB |
| **Scheduling** | Amazon EventBridge Scheduler |
| **Calls & SMS** | Twilio Voice / SMS REST API, called with Python `urllib` |
| **Contact page** | Plain HTML / CSS / JavaScript on S3 |
| **Dev tools** | Android Studio, AWS CLI, Git/GitHub |

---

## 📁 Project Structure

```text
NightWalk/
├── app/                        # Android source files (Kotlin)
│   ├── HomeActivity.kt         # Home screen: pick contacts, start a trip
│   ├── TripActivity.kt         # Active-trip screen with countdown
│   ├── TripService.kt          # Foreground service: location updates every ~3 min
│   ├── AlarmReceiver.kt        # Fires at the deadline
│   ├── AlarmActivity.kt        # Full-screen alarm: two checks, +15, Help, Call 112
│   ├── AlarmSoundManager.kt    # Alarm sound control
│   ├── ApiClient.kt            # Talks to the AWS API
│   ├── DeviceStateUtils.kt     # Battery and network state helpers
│   ├── MainActivity.kt         # Developer-only alarm test screen
│   ├── Theme.kt / Color.kt / Type.kt   # Compose theme
│   └── AndroidManifest.xml     # Permissions and components
├── backend/
│   ├── lambda_function.py      # The entire backend (single Lambda)
│   └── contact_page.html       # The page contacts see (hosted on S3)
├── docs/
│   └── SETUP.md                # Extra setup notes
├── .gitignore                  # Blocks keys, .env files, build output
└── README.md                   # You are here
```

---

## 🚀 Getting Started (Step by Step)

> 🟢 **Beginner-friendly.** Follow the parts in order: Part A is the cloud, Part B is the app, Part C is the test.
> Just want to see it work? Watch the [demo video](YOUR_YOUTUBE_LINK_HERE).

### ✅ What you need

- A free **[AWS account](https://aws.amazon.com/free/)** and the **[AWS CLI](https://aws.amazon.com/cli/)** (run `aws configure` once)
- A free **[Twilio trial account](https://www.twilio.com/try-twilio)** (gives you an Account SID, Auth Token, and a phone number)
- **[Android Studio](https://developer.android.com/studio)** and an Android phone (Android 12+) with USB debugging on
- **Git**

> ⚠️ **Twilio trial rule:** trial accounts can only call or text **numbers you've verified** in the Twilio console. Verify your own number and any test contacts first, and only use people who have **agreed** to be test contacts.

### 📥 Step 0: Get the code

```bash
git clone https://github.com/lakshmivallabh25/NightWalk.git
cd NightWalk
```

### ☁️ Part A: Deploy the AWS backend

**A1. Create the DynamoDB table**
- Console → **DynamoDB → Create table**
- Name: `NightWalkTrips` · Partition key: `tripId` (String)
- Add a **Global Secondary Index** on `token` (String), used to find a trip from a contact link
- Enable **TTL** on the attribute `ttl`

**A2. Create the Lambda function**
- Console → **Lambda → Create function** → Runtime **Python 3.12**
- Paste the contents of `backend/lambda_function.py` and click **Deploy**
- Give its IAM role least-privilege access to DynamoDB (`NightWalkTrips` and its index), EventBridge Scheduler (`CreateSchedule`), and `iam:PassRole` for the role in A3

**A3. Create a role for EventBridge Scheduler**
- Create an IAM role that **EventBridge Scheduler** can assume, with permission to `lambda:InvokeFunction` on your function
- Copy its ARN for `SCHEDULER_ROLE_ARN` below

**A4. Set environment variables** (Lambda → Configuration → Environment variables)

| Variable | Meaning | Example |
|---|---|---|
| `TABLE_NAME` | DynamoDB table | `NightWalkTrips` |
| `TWILIO_SID` | Twilio Account SID | *(from Twilio console)* |
| `TWILIO_TOKEN` | Twilio Auth Token | *(from Twilio console)* |
| `TWILIO_FROM` | Your Twilio phone number | `+1XXXXXXXXXX` |
| `CONTACT_PAGE_URL` | URL of the S3 contact page | `http://<bucket>.s3-website.ap-south-1.amazonaws.com` |
| `ESCALATION_GAP` | Seconds between contacts | `120` |
| `SCHEDULER_ROLE_ARN` | Role from step A3 | `arn:aws:iam::...:role/...` |

> 🔒 **Never put these values in code or Git.** They live only in Lambda's settings.

**A5. Create the API**
- Console → **API Gateway → HTTP API** → add a `POST /` route integrated with your Lambda and enable CORS
- Copy the **Invoke URL**

**A6. Host the contact page on S3**
- Create a bucket, enable **Static website hosting**, and upload `backend/contact_page.html` as the index page
- In that file, set `API` to your Invoke URL from A5, then upload it again

**A7. Test the backend**

```bash
curl -X POST "<YOUR_API_URL>" \
  -H "Content-Type: application/json" \
  -d '{"action":"health"}'
```

Expected: `{"ok": true, "service": "nightwalk", "table": "NightWalkTrips"}` ✅

### 📱 Part B: Build the Android app

> The `app/` folder holds the Kotlin source files and manifest. Android Studio supplies the Gradle files and resources.

**B1.** In Android Studio: **New Project → Empty Activity (Jetpack Compose)** · Name `NightWalk` · Package `com.nightwalk` · Min SDK **API 26**

**B2.** Copy the `.kt` files from `app/` into the project's `com.nightwalk` source folder and merge the permissions and components from `AndroidManifest.xml`.

**B3.** In `ApiClient.kt`, set `BASE` to your Invoke URL from A5:

```kotlin
const val BASE = "https://<your-api-id>.execute-api.ap-south-1.amazonaws.com"
```

**B4.** Connect your phone by USB, press **Run ▶**, and grant the permissions when asked: location, notifications, exact alarms, and full-screen / display over lock screen.

**B5.** On the phone: **Settings → Apps → Night Walk → Battery → Unrestricted**. Some phone brands kill background apps otherwise.

### 🧪 Part C: Try it end to end (2 minutes)

1. Open the app and add **one verified test contact** in international format (e.g. `+919876543210`).
2. Start a **1-minute test trip** and lock your phone.
3. After a minute the **full-screen alarm** rings. **Don't answer it.**
4. Watch **CloudWatch → Logs** for a line starting with `notified:`.
5. Your contact's phone **rings** with the spoken alert.
6. Open the link from the SMS and tap **I'VE GOT THIS**. The chain stops. 🎉

---

## 🔌 API Reference

One endpoint, one Lambda. Send a JSON body with an `"action"` field.

| Action | Called by | Purpose |
|---|---|---|
| `health` | Anyone | Quick "is it alive?" check |
| `create` | App | Start a trip (1–3 contacts, 1–180 min) and schedule the deadline |
| `extend` | App | Push the deadline back (e.g. +15 min) |
| `confirm` | App | "I'M HOME SAFE": ends the trip and stops escalation |
| `location` | App | Upload last known location during a trip |
| `status` | Contact page | Fetch trip details for a token link |
| `ack` | Contact page | "I'VE GOT THIS": stops the chain |
| `help` | App | "Help now": escalate immediately |
| `escalate` | EventBridge (internal) | One step of the escalation chain |

Example: starting a trip

```json
{
  "action": "create",
  "traveler": "Priya",
  "durationMin": 45,
  "homeAddress": "Plot 12, Kukatpally, Hyderabad",
  "contacts": [
    { "name": "Mom",      "phone": "+919876543210" },
    { "name": "Roommate", "phone": "+919123456780" }
  ]
}
```

---

## 🔐 Security & Privacy

A safety app handles sensitive data, so privacy was designed in from the start.

| Principle | How it's done |
|---|---|
| **No secrets in code or Git** | No AWS keys in the app or repo. Lambda uses **IAM roles**, Twilio credentials live in Lambda environment variables, and `.gitignore` blocks `.env`, `.pem` and credential files. |
| **Unguessable links** | Each trip gets a random, URL-safe token (144 bits) generated with Python's `secrets` module, checked server-side, and valid only for that trip. |
| **Strict input checks** | Phone numbers must be valid **E.164**; coordinates, durations and name lengths are validated; at most 3 contacts per trip. |
| **Auto-delete in 24 hours** | DynamoDB **TTL** removes the trip and its location data. |
| **Location only on a trip** | Nothing is collected off-trip, and the app is idle between trips. |
| **Consent-based contacts** | You type your home and contacts yourself. Nothing is scraped or inferred, and contacts should be people who agreed. |
| **Least privilege** | The backend gets only the permissions it needs. |

---

## ⚖️ Honest Scope & Limitations

> ⚠️ **Night Walk is a check-in safety net, NOT a guarantee of safety.**
> In an emergency, **call 112 first.** The alarm screen always has a Call 112 button.

Being clear about the boundaries is part of building this responsibly:

- It **alerts the people you chose.** It does not contact police or ambulance for you.
- It is **not live tracking or surveillance.** Location is the *last known* position, collected only during a trip.
- Delivery depends on phone networks and on contacts answering.
- Twilio's **trial** account only reaches verified numbers and has usage limits. A production version would need a paid plan and compliance with local SMS regulations.
- Night Walk is a hackathon MVP, not a certified emergency product.

---

## 🔭 Future Work

Cuts made deliberately to ship a working MVP in four days:

- 🚦 Traffic-aware ETA suggestions
- 📍 Places autocomplete for the home address
- 🏠 Geofence nudge when you arrive home
- 🧭 Off-route prompts
- 🔁 Boot receiver to restore alarms after a phone restart
- 📧 Email backup via Amazon SES
- 🔏 HMAC-signed links and stronger API authentication

**Never-cut principles:** one-tap trips · explicit one-time home entry · full-screen alarm · battery-first · Call 112 · cloud escalation · consented contacts · never claim a safety guarantee.

---

## 🤖 AI Disclosure & Credits

The Winter Hacks rules ask participants to list the AI tools they used. Here is mine, openly:

| Tool | Used for |
|---|---|
| **AI coding assistant (Claude)** | Helped scaffold and debug the AWS backend (Lambda, EventBridge Scheduler, Twilio integration), plus parts of the Android code and this documentation, under my direction and review. |
| **Google Gemini (in Android Studio)** | IDE-level fixes: syntax and Gradle issues, exact-alarm permissions, coroutine/threading corrections, and Android 14 foreground-service compliance. |

**Human-led decisions:** the product idea, the cloud-first architecture, the escalation design, and all security and privacy choices were made by me.

**Third-party services & libraries**
- [Twilio](https://www.twilio.com/): voice and SMS (trial account)
- [AWS SDK for Python (boto3)](https://github.com/boto/boto3): Apache-2.0
- Jetpack Compose and AndroidX: Apache-2.0
- Google Maps embed on the contact page to show the location pin

---

<div align="center">

### Built with ❤️ by **[Lakshmi Vallabh](https://www.linkedin.com/in/lakshmi-vallabh-d-50a86636a/)**
*Solo build · WeMakeDevs × AWS Winter Hacks 2026*

**⭐ If this idea resonates, star the repo.**

*Night Walk is a check-in aid, not a guarantee of safety. In an emergency, call **112**.*

</div>
