# CareBridge — Post-Discharge Triage & Recovery Platform

**CareBridge** is a native Android application built with **Kotlin**, **Jetpack Compose (Material 3)**, **SQLite**, **AlarmManager**, and **Google ML Kit On-Device Text Recognition**. It helps post-surgical patients manage medications, scan paper discharge summaries, schedule hospital follow-up visits, triage symptoms across a 3-tier clinical escalation workflow, and export **HL7 FHIR R4** recovery reports.

---

## System Architecture

```mermaid
flowchart TD
    App["CareBridgeApplication<br/>(Registers Notification Channels)"] --> Main["MainActivity<br/>(Requests POST_NOTIFICATIONS & Hosts UI)"]
    Main --> Root["CareBridgeSingleAppRoot + SingleCareBridgeViewModel"]
    Root --> DB["CareBridgeDatabase<br/>(SQLiteOpenHelper - 7 Tables)"]
    Root --> OCR["CareBridgeDocumentScanner<br/>(Google ML Kit Text Recognition)"]
    Root --> FHIR["CareBridgeFhirSync<br/>(HL7 FHIR R4 JSON Bundle Builder)"]
    Root --> Alarm["CareBridgeAlarmScheduler<br/>(AlarmManager Exact Alarms & Snooze)"]
    Root --> Notif["CareBridgeNotificationHelper<br/>(Med, Triage & Caregiver Channels)"]
    Alarm --> ReminderRx["MedicationReminderReceiver"]
    ReminderRx --> ActionRx["MedicationActionReceiver<br/>(Taken / Snooze 10m)"]
    ActionRx --> DB
    BootRx["BootReceiver<br/>(Restores Alarms on Reboot)"] --> DB
    BootRx --> Alarm
```

---

## Key Features

### 1. Recovery Dashboard (`Today`)
- **Active Patient Header & Multi-Patient Quick Actions:** Displays the active patient (`Eleanor Vance` by default), recovery pathway, days post-discharge, plus **Add Patient** and **Patients** switcher buttons.
- **Medication Schedule & Dose Logging:** Interactive scheduled dose checklist and as-needed (PRN) dose logging backed by SQLite persistence.
- **Paracetamol 6-Hour Safety Guard:** Checks recent logged Paracetamol doses and shows a confirmation warning if another dose is logged within 6 hours.
- **Active Escalation Banner & Hotline:** Surfaces unresolved Tier 3 triage alerts at the top of the screen with **Call Hotline Now** (`ACTION_DIAL`) and **Mark Resolved** actions.
- **Diagnostics & Reliability Tools:** Test notifications (**Test Med Alarm** / **Med Reminder** / **Tier 3 Alert**), battery optimization exemption, exact alarm settings, hotline editing, and **Reset SQLite to Defaults**.

### 2. Medication Entry & Discharge OCR (`Add`)
- **Manual Add / Edit Form:** Add or update scheduled or as-needed medications with dosage, instructions, and custom reminder times.
- **Scan Discharge Paper (Google ML Kit OCR):** Capture a photo via **Camera** or pick an image from **Gallery** (`CareBridgeDocumentScanner`), extract medication entries automatically, and tap **Add all to my medicines** to save them to SQLite and schedule reminders.

### 3. Hospital Follow-Up Scheduling (`Appointments`)
- **Schedule, Reschedule & Cancel:** Manage clinic visits with doctor name, department, visit type, date/time, location, preparation notes, and transport assistance flags.
- **Filter Tabs:** Filter visits by `Upcoming`, `Past`, and `All`.

### 4. Rule-Based Symptom Triage (`Triage`)
- **3 Clinical Assessment Categories:**
  - *Surgical Incision & Drainage*
  - *Temperature & Chills*
  - *Pain Level & Medication Response*
- **3-Tier Escalation Engine:**
  - **Tier 1 (Normal Recovery):** Self-care guidance logged to SQLite.
  - **Tier 2 (Monitor at Home):** Home observation instructions + triage notification.
  - **Tier 3 (Seek Urgent Care):** High-priority triage notification, active dashboard escalation banner, and automated caregiver alert dispatch.

### 5. Care Team, Dose Audit & HL7 FHIR R4 Export (`Care Team`)
- **Patients Directory:** Register new patients and switch active profiles.
- **Caregivers & Hospital Contacts:** Add, edit, delete, and call primary caregivers and hospital/clinic contacts.
- **Dose History Audit Log:** Chronological dose history grouped by date.
- **Export Report for Hospital:** Generates an **HL7 FHIR R4** JSON Transaction Bundle (`Patient`, `CarePlan`, `MedicationRequest`, and LOINC/SNOMED-coded `Observation` resources) with one-tap **Copy** to clipboard.

---

## Project Structure

```text
app/src/main/
├── AndroidManifest.xml
└── java/com/carebridge/app/
    ├── CareBridgeApplication.kt            # Application startup & notification channel registration
    ├── MainActivity.kt                     # Single-activity Compose entry point & runtime notification permission
    ├── CareBridgeSingleAppRoot.kt          # Data models, ViewModel, Compose navigation & all 5 screens
    ├── data/
    │   ├── CareBridgeDatabase.kt           # SQLiteOpenHelper persistence across 7 tables
    │   ├── CareBridgeDocumentScanner.kt    # Google ML Kit Vision OCR & discharge text parser
    │   └── CareBridgeFhirSync.kt           # HL7 FHIR R4 JSON Transaction Bundle serializer
    └── notifications/
        ├── CareBridgeNotificationHelper.kt # 3 notification channels + Med/Triage/Caregiver builders
        ├── CareBridgeAlarmScheduler.kt     # Exact daily & 10-minute snooze AlarmManager scheduler
        ├── MedicationReminderReceiver.kt   # Displays reminder notifications with Taken / Snooze 10m buttons
        ├── MedicationActionReceiver.kt     # Logs dose or schedules snooze directly from notification actions
        └── BootReceiver.kt                 # Re-schedules active medication alarms after device reboot
```

### SQLite Database Tables (`CareBridgeDatabase.kt`)
`medications` · `dose_logs` · `triage_logs` · `sync_events` · `contacts` · `appointments` · `patients`

### Pre-Loaded Sample Baseline
- **Patient:** Eleanor Vance (Age 46, `PT-84920`, *Post-Appendectomy Recovery*)
- **Primary Caregiver:** Marcus Vance (Spouse, `(555) 234-5678`)
- **Medications:** Amoxicillin `500 mg` (`08:00 AM`, `08:00 PM`), Paracetamol `650 mg` (PRN pain, 6h safety guard), Ondansetron `4 mg` (PRN nausea)
- **Follow-Up Visit:** Dr. Sarah Jenkins, MD, FACS — Metropolitan Surgical Associates (Suite 402)

---

## Languages, Frameworks & Technologies Used

### Languages & Data Formats
- **Kotlin (`2.0.21`):** Primary language for UI, ViewModel, SQLite database layer, BroadcastReceivers, OCR parsing, and FHIR bundle generation.
- **Kotlin DSL (`.kts`):** Gradle build scripts (`build.gradle.kts`, `app/build.gradle.kts`, `settings.gradle.kts`).
- **SQL (SQLite):** Relational schema definition, CRUD queries, and migrations in `CareBridgeDatabase.kt`.
- **XML:** `AndroidManifest.xml`, vector drawables, adaptive launcher icons, themes, colors, and string resources (`app/src/main/res/`).
- **JSON (`org.json`):** Standards-compliant HL7 FHIR R4 Transaction Bundle serialization in `CareBridgeFhirSync.kt`.
- **Shell / Batch:** Cross-platform Gradle Wrapper scripts (`gradlew` for Bash/macOS/Linux and `gradlew.bat` for Windows).

### UI Frameworks & Jetpack Libraries
- **Jetpack Compose (BOM `2024.05.00`):** Declarative UI toolkit powering all 5 screens and modal sheets/dialogs.
- **Material Design 3 & Material Icons Extended:** `androidx.compose.material3` and `material-icons-extended`.
- **AndroidX Core KTX (`1.13.1`) & Activity Compose (`1.9.0`):** `ComponentActivity.setContent` and `ActivityResultContracts` (permissions, camera, gallery).
- **AndroidX Lifecycle & ViewModel (`2.7.0`):** `AndroidViewModel`, `lifecycle-viewmodel-compose`, and Compose state management.
- **Kotlin Coroutines:** Asynchronous state updates via `rememberCoroutineScope`.

### On-Device ML, Persistence, System APIs & Standards
- **Google ML Kit Vision Text Recognition (`16.0.0`):** `com.google.mlkit:text-recognition` for on-device optical character recognition of paper discharge instructions.
- **SQLite (`SQLiteOpenHelper` / `SQLiteDatabase`):** Offline-first local database across 7 tables.
- **Android `AlarmManager` & `BroadcastReceiver`:** Exact medication reminders, 10-minute snooze alarms, notification quick actions, and `BOOT_COMPLETED` alarm recovery.
- **Android Notification Channels (`NotificationManagerCompat`):** High- and default-priority channels for medication reminders, Tier 2/Tier 3 triage escalations, and caregiver alerts.
- **Android System Intents & Power APIs:** Phone dialer (`ACTION_DIAL`), battery optimization exemption (`PowerManager` / `Settings`), and exact alarm settings.
- **Healthcare Interoperability Standards:** **HL7 FHIR R4** (`Patient`, `CarePlan`, `MedicationRequest`, `Observation`), **LOINC**, **SNOMED CT**, and **RxNorm** coding.

### Build Toolchain & SDK Requirements
- **Android Gradle Plugin (AGP):** `8.7.3` · **Gradle Wrapper:** `8.12`
- **Android SDK:** `compileSdk 34` · `targetSdk 34` · `minSdk 26` (Android 8.0+)
- **Java / JVM:** Source & Target `17` (Gradle Daemon toolchain `21`)

---

## How to Build & Run

### Option A: Android Studio (Recommended — Windows, macOS, or Linux)
1. Clone the repository:
   ```bash
   git clone https://github.com/vansht14/Carebridge_healthcare_appointment-app.git
   cd Carebridge_healthcare_appointment-app
   ```
2. Open **Android Studio** -> **File > Open...** -> select the cloned `Carebridge_healthcare_appointment-app` folder.
3. Wait for Gradle sync to finish (Android Studio generates `local.properties` automatically for your Android SDK).
4. Select an Android emulator or physical device (Android 8.0 / API 26+) and click **Run** (`Shift + F10`).

### Option B: Command Line (Gradle Wrapper)
- **Windows (PowerShell):**
  ```powershell
  .\gradlew.bat assembleDebug
  .\gradlew.bat installDebug   # Installs on a connected device/emulator
  ```
- **macOS / Linux:**
  ```bash
  ./gradlew assembleDebug
  ./gradlew installDebug       # Installs on a connected device/emulator
  ```
*(Note: CLI builds require `ANDROID_HOME` set or a `local.properties` file with `sdk.dir=...`. Opening once in Android Studio creates `local.properties` automatically.)*

---

## Quick Evaluation Walkthrough (Testing Every Feature)

1. **Launch & Permissions:** Grant notification permission when prompted on Android 13+. On **Today**, verify the patient card (`Eleanor Vance`), scheduled doses, and PRN medications.
2. **Dose Logging & Safety Check:** Mark a scheduled dose as taken, then tap Paracetamol twice to observe the **6-Hour Interval Warning** dialog.
3. **Add Medication & OCR (`Add` tab):** Add a custom medicine with reminder times, or tap **Camera** / **Gallery** under *Scan discharge paper* to run Google ML Kit text recognition and import extracted medicines.
4. **Appointments (`Appointments` tab):** Schedule, reschedule, or cancel a hospital visit and toggle between `Upcoming`, `Past`, and `All`.
5. **3-Tier Triage & Urgent Alerts (`Triage` tab):** Select a symptom category (e.g., *Temperature & Chills*) and pick the severe option (`101.5°F or higher`) to trigger a **Tier 3** alert notification, caregiver dispatch banner, and red dashboard escalation card (**Call Hotline Now** / **Mark Resolved**).
6. **Care Team & HL7 FHIR R4 Export (`Care Team` tab):** Switch or register patients, manage caregiver/hospital contacts, inspect **Dose history**, and tap **Export report for hospital** to view and copy the HL7 FHIR R4 JSON bundle.
7. **Reset Baseline:** Open **Settings & Diagnostics** (from the settings icon on **Today**) to fire test notifications (**Med Reminder** / **Tier 3 Alert**) or tap **Reset SQLite to Defaults** to restore clean sample data.
