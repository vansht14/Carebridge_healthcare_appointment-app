# CareBridge — Post-Discharge Triage & Recovery Platform

**CareBridge** is a native Android application built with **Kotlin**, **Jetpack Compose (Material 3)**, **SQLite**, **AlarmManager**, and **Google ML Kit Vision OCR**. It helps post-surgical patients manage medications, track recovery milestones, scan paper discharge instructions, triage symptoms across a 3-tier clinical escalation model, and export **HL7 FHIR R4** recovery reports.

---

## Features

### 1. Recovery Dashboard (`Today`)
- **Post-Discharge Tracking:** Displays active patient recovery progress, days post-discharge, and adherence status.
- **Medication Schedule & Dose Logging:** Interactive checkboxes for scheduled doses and as-needed (PRN) medications backed by SQLite persistence.
- **Paracetamol Safety Guard:** Checks recent logged doses and warns if a new dose is logged within the 6-hour interval window.
- **Urgent Escalation Banner & Hotline:** Surfaces active Tier 3 alerts across the dashboard and provides one-touch surgical hotline dialing (`ACTION_DIAL`).
- **Diagnostics & Reliability:** Built-in settings dialog for testing notifications, requesting battery optimization exemption, configuring exact alarms, and resetting the local SQLite database.

### 2. Medication Entry & Discharge OCR (`Add`)
- **Manual Medication Builder:** Add or edit scheduled or PRN medications with custom dosages, instructions, and reminder times.
- **Google ML Kit On-Device OCR:** Capture a photo via camera or pick an image from the gallery (`CareBridgeDocumentScanner`) to extract raw discharge text and parse medications directly into the recovery plan, with a preloaded surgical discharge summary template for quick testing.

### 3. Hospital Follow-Up Scheduling (`Appointments`)
- **Appointment Management:** Schedule, reschedule, and cancel follow-up visits with department, visit type, location, preparation notes, and transport assistance flags.
- **Filter Views:** Switch between `Upcoming`, `Past`, and `All` appointments.

### 4. Rule-Based Symptom Triage (`Triage`)
- **3 Clinical Assessment Categories:**
  - *Surgical Incision & Drainage*
  - *Temperature & Chills*
  - *Pain Level & Medication Response*
- **3-Tier Escalation Model:**
  - **Tier 1 (Normal Recovery):** Self-care guidance logged to the audit trail.
  - **Tier 2 (Monitor at Home):** Home observation advice and system notification prompt.
  - **Tier 3 (Seek Urgent Care):** High-priority notification alert, active escalation banner, and automated caregiver alert dispatch.

### 5. Care Team, Multi-Patient & FHIR Export (`Care Team`)
- **Multi-Patient Directory:** Register new patient profiles and switch the active patient.
- **Caregiver & Hospital Contacts:** Add, edit, call, and manage primary caregivers and hospital/clinic contacts.
- **Dose History Audit Log:** Chronological dose log grouped by date.
- **HL7 FHIR R4 Export:** Generates a standards-compliant HL7 FHIR R4 JSON Transaction Bundle (`Patient`, `CarePlan`, `MedicationRequest`, and LOINC/SNOMED-coded `Observation` resources) with one-tap clipboard copy.

---

## Background Alarms & Notifications

CareBridge registers three notification channels via `CareBridgeNotificationHelper`:
- **`carebridge_channel_medications` (High Importance):** Exact medication reminders via `AlarmManager` (`CareBridgeAlarmScheduler` + `MedicationReminderReceiver`) with **Taken** and **Snooze 10m** notification actions (`MedicationActionReceiver`), plus automatic alarm restoration after reboot (`BootReceiver`).
- **`carebridge_channel_triage_escalation` (High Importance):** Urgent surgical escalation alerts for Tier 2 and Tier 3 triage outcomes.
- **`carebridge_channel_caregiver` (Default Importance):** Confirmation alerts when primary caregivers are notified.

---

## Project Structure

```text
app/src/main/
├── AndroidManifest.xml
└── java/com/carebridge/app/
    ├── CareBridgeApplication.kt            # Application startup & notification channel registration
    ├── MainActivity.kt                     # Single-activity Compose entry point & POST_NOTIFICATIONS permission
    ├── CareBridgeSingleAppRoot.kt          # Models, ViewModel, Compose navigation & all 5 feature screens
    ├── data/
    │   ├── CareBridgeDatabase.kt           # SQLiteOpenHelper persistence (patients, meds, doses, triage, appointments, contacts)
    │   ├── CareBridgeDocumentScanner.kt    # Google ML Kit Text Recognition & discharge medication parser
    │   └── CareBridgeFhirSync.kt           # HL7 FHIR R4 JSON Transaction Bundle serializer
    └── notifications/
        ├── CareBridgeNotificationHelper.kt # Notification channels & medication/triage/caregiver builders
        ├── CareBridgeAlarmScheduler.kt     # Exact daily & snooze AlarmManager scheduling
        ├── MedicationReminderReceiver.kt   # BroadcastReceiver displaying reminders with Taken/Snooze actions
        ├── MedicationActionReceiver.kt     # BroadcastReceiver handling Taken/Snooze from notifications
        └── BootReceiver.kt                 # Restores scheduled alarms on BOOT_COMPLETED / package replace
```

---

## Tech Stack & Requirements

- **Language:** Kotlin `2.0.21`
- **UI:** Jetpack Compose BOM `2024.05.00` (Material 3)
- **Android Gradle Plugin:** `8.7.3` | **Gradle Wrapper:** `8.12`
- **SDK:** `compileSdk 34` | `targetSdk 34` | `minSdk 26` | **Java:** `17`
- **OCR:** `com.google.mlkit:text-recognition:16.0.0`

---

## Getting Started

1. Clone the repository:
   ```bash
   git clone https://github.com/vansht14/Carebridge_healthcare_appointment-app.git
   cd Carebridge_healthcare_appointment-app
   ```
2. Open the cloned folder in **Android Studio** (**File > Open...**). Android Studio will sync Gradle and generate `local.properties` for your Android SDK (API 34) automatically.
3. Select an Android emulator or physical device (Android 8.0+ / API 26+) and click **Run** (`Shift + F10`).
4. Or build a debug APK from Windows PowerShell using the included wrapper:
   ```powershell
   .\gradlew.bat assembleDebug
   ```
