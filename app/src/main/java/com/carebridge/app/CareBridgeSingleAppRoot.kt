package com.carebridge.app

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.automirrored.filled.SendToMobile
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.carebridge.app.data.*
import com.carebridge.app.notifications.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

/* =========================================================================
 * 1. DATA MODELS & ENUMS
 * ========================================================================= */

enum class SingleMedicationStatus { PENDING, TAKEN, SKIPPED }

enum class SingleTriageTier(val label: String, val tierNumber: Int) {
    TIER_1_NORMAL("Tier 1: Normal Recovery", 1),
    TIER_2_MONITOR("Tier 2: Monitor at Home", 2),
    TIER_3_URGENT("Tier 3: Seek Urgent Care", 3)
}

enum class SingleEscalationStatus { ACTIVE_ALERT, ACKNOWLEDGED, RESOLVED }

enum class SingleAppointmentFilter { UPCOMING, PAST, ALL }

data class SingleCaregiverContact(
    val name: String,
    val relationship: String,
    val phone: String,
    val email: String,
    val notificationStatus: String = "Active & Synced",
    val lastSynced: String = "Just now"
)

data class SinglePatientProfile(
    val id: String = "PT-84920",
    val name: String = "Eleanor Vance",
    val age: Int = 46,
    val pathway: String = "Post-Appendectomy Recovery",
    val surgeryType: String = "Laparoscopic Appendectomy",
    val dischargeDate: String = "Oct 18, 2026",
    val dayPostDischarge: Int = 5,
    val hospitalHotline: String = "1-800-275-2273",
    val surgicalClinicPhone: String = "(555) 439-0199",
    val caregiver: SingleCaregiverContact
)

data class SingleMedication(
    val id: String,
    val name: String,
    val dosage: String,
    val frequency: String,
    val scheduledTimes: List<String>,
    val instructions: String,
    val status: SingleMedicationStatus = SingleMedicationStatus.PENDING,
    val lastTakenTimestamp: String? = null,
    val purpose: String = "Post-Surgical Care",
    val isAsNeeded: Boolean = false,
    val maxDailyDoseMg: Int = 0,
    val doseUnitMg: Int = 0
)

data class SingleFollowUpVisit(
    val id: String,
    val doctorName: String,
    val clinicName: String,
    val date: String,
    val time: String,
    val location: String,
    val preparationNotes: String,
    val daysUntil: Int,
    val isCompleted: Boolean = false,
    val department: String = "General Surgery",
    val visitType: String = "In-Person Clinic Visit",
    val contactPhone: String = "(555) 439-0199",
    val status: String = "Confirmed",
    val symptomsOrReason: String = "Post-surgical recovery check & staple removal",
    val transportAssistance: Boolean = false
)

data class SingleTriageLogEntry(
    val id: String,
    val timestamp: String,
    val primarySymptom: String,
    val specificFindings: List<String>,
    val tier: SingleTriageTier,
    val clinicalGuidance: String,
    val actionTaken: String,
    val escalationStatus: SingleEscalationStatus,
    val caregiverNotified: Boolean = false,
    val resolvedTimestamp: String? = null
)

data class SingleTriageAnswerOption(
    val text: String,
    val resultingTier: SingleTriageTier,
    val clinicalNote: String
)

data class SingleTriageQuestion(
    val id: String,
    val question: String,
    val options: List<SingleTriageAnswerOption>
)

data class SingleTriageCategory(
    val id: String,
    val title: String,
    val subtitle: String,
    val iconKey: String,
    val questions: List<SingleTriageQuestion>
)

/* =========================================================================
 * 2. SAMPLE CLINICAL DATA
 * ========================================================================= */

object SingleCareBridgeMockData {
    val patient = SinglePatientProfile(
        id = "PT-84920",
        name = "Eleanor Vance",
        pathway = "Post-Appendectomy Recovery",
        dischargeDate = "Oct 18, 2026",
        dayPostDischarge = 5,
        hospitalHotline = "1-800-275-2273",
        surgicalClinicPhone = "(555) 439-0199",
        caregiver = SingleCaregiverContact(
            name = "Marcus Vance",
            relationship = "Spouse",
            phone = "(555) 234-5678",
            email = "marcus.vance@carebridge.net"
        )
    )

    val medications = listOf(
        SingleMedication(
            id = "med-1",
            name = "Amoxicillin",
            dosage = "500 mg",
            frequency = "2x daily (Every 12h with meals)",
            scheduledTimes = listOf("08:00 AM", "08:00 PM"),
            instructions = "Take with a full meal and water. Complete entire 7-day course.",
            status = SingleMedicationStatus.TAKEN,
            lastTakenTimestamp = "Today, 08:05 AM",
            purpose = "Antibiotic prophylaxis",
            isAsNeeded = false
        ),
        SingleMedication(
            id = "med-2",
            name = "Paracetamol (Acetaminophen)",
            dosage = "650 mg",
            frequency = "Every 6 hours as needed for surgical site pain",
            scheduledTimes = emptyList(),
            instructions = "Take for surgical incision pain. Wait at least 6 hours between doses. Max 3,000 mg in 24 hours.",
            status = SingleMedicationStatus.PENDING,
            purpose = "Surgical site pain relief",
            isAsNeeded = true,
            maxDailyDoseMg = 3000,
            doseUnitMg = 650
        ),
        SingleMedication(
            id = "med-3",
            name = "Ondansetron",
            dosage = "4 mg",
            frequency = "Every 8 hours as needed for nausea",
            scheduledTimes = emptyList(),
            instructions = "Dissolve on tongue 30 mins before eating if nausea occurs.",
            status = SingleMedicationStatus.PENDING,
            purpose = "Post-operative nausea & vomiting",
            isAsNeeded = true,
            maxDailyDoseMg = 12,
            doseUnitMg = 4
        )
    )

    val appointments = listOf(
        SingleFollowUpVisit(
            id = "apt-1",
            doctorName = "Dr. Sarah Jenkins, MD, FACS",
            clinicName = "Metropolitan Surgical Associates - Suite 402",
            date = "Oct 25, 2026",
            time = "10:30 AM",
            location = "450 Medical Center Blvd, Pavilion B, Floor 4",
            preparationNotes = "Fast 2 hours prior. Do not apply lotion to incision. Bring all current medications. Staple removal check.",
            daysUntil = 2
        )
    )

    val triageLogs = listOf(
        SingleTriageLogEntry(
            id = "trg-101",
            timestamp = "Yesterday at 02:15 PM",
            primarySymptom = "General Fatigue & Soreness",
            specificFindings = listOf("Mild incision tightness", "Energy 6/10", "No fever"),
            tier = SingleTriageTier.TIER_1_NORMAL,
            clinicalGuidance = "Normal surgical healing response. Continue light walking and resting.",
            actionTaken = "Self-care guidelines reviewed; resting comfortably.",
            escalationStatus = SingleEscalationStatus.RESOLVED,
            caregiverNotified = false
        ),
        SingleTriageLogEntry(
            id = "trg-102",
            timestamp = "2 days ago at 11:30 AM",
            primarySymptom = "Appetite & Digestion",
            specificFindings = listOf("Tolerating clear liquids and toast", "No nausea"),
            tier = SingleTriageTier.TIER_1_NORMAL,
            clinicalGuidance = "Diet progression proceeding according to discharge pathway.",
            actionTaken = "Advance to soft foods as tolerated.",
            escalationStatus = SingleEscalationStatus.RESOLVED,
            caregiverNotified = false
        )
    )

    val triageCategories = listOf(
        SingleTriageCategory(
            id = "cat-wound",
            title = "Surgical Incision & Drainage",
            subtitle = "Redness, swelling, warmth, or fluid leakage",
            iconKey = "wound",
            questions = listOf(
                SingleTriageQuestion(
                    id = "q-wound-1",
                    question = "How does your abdominal incision appear right now?",
                    options = listOf(
                        SingleTriageAnswerOption(
                            text = "Clean, closed edges, minimal clear fluid on dressing",
                            resultingTier = SingleTriageTier.TIER_1_NORMAL,
                            clinicalNote = "Expected post-operative healing. Keep dry and clean."
                        ),
                        SingleTriageAnswerOption(
                            text = "Mild redness along incision edge, slightly tender, no bad odor",
                            resultingTier = SingleTriageTier.TIER_2_MONITOR,
                            clinicalNote = "Borderline erythema. Mark border with surgical pen, re-check in 4 hours."
                        ),
                        SingleTriageAnswerOption(
                            text = "Thick yellow/green pus, foul odor, or expanding hot redness > 2 inches",
                            resultingTier = SingleTriageTier.TIER_3_URGENT,
                            clinicalNote = "High risk of deep surgical site infection (SSI). Immediate surgeon contact required."
                        )
                    )
                )
            )
        ),
        SingleTriageCategory(
            id = "cat-fever",
            title = "Temperature & Chills",
            subtitle = "Body temperature monitoring & systemic signs",
            iconKey = "fever",
            questions = listOf(
                SingleTriageQuestion(
                    id = "q-fever-1",
                    question = "What is your oral temperature reading?",
                    options = listOf(
                        SingleTriageAnswerOption(
                            text = "Under 100.4°F (38.0°C) - No chills",
                            resultingTier = SingleTriageTier.TIER_1_NORMAL,
                            clinicalNote = "Normal post-operative range. Stay hydrated."
                        ),
                        SingleTriageAnswerOption(
                            text = "100.4°F to 101.4°F - Feeling flushed or mild shivers",
                            resultingTier = SingleTriageTier.TIER_2_MONITOR,
                            clinicalNote = "Low-grade atelectasis or inflammatory fever. Perform deep breathing and re-check in 2 hours."
                        ),
                        SingleTriageAnswerOption(
                            text = "101.5°F (38.6°C) or higher, or shaking chills / teeth-chattering",
                            resultingTier = SingleTriageTier.TIER_3_URGENT,
                            clinicalNote = "Significant clinical fever spike. Alert surgical team immediately."
                        )
                    )
                )
            )
        ),
        SingleTriageCategory(
            id = "cat-pain",
            title = "Pain Level & Medication Response",
            subtitle = "Breakthrough pain and medication adequacy",
            iconKey = "pain",
            questions = listOf(
                SingleTriageQuestion(
                    id = "q-pain-1",
                    question = "How severe is your pain on a scale of 0 to 10?",
                    options = listOf(
                        SingleTriageAnswerOption(
                            text = "0 to 3 - Mild, easily relieved with prescribed Paracetamol",
                            resultingTier = SingleTriageTier.TIER_1_NORMAL,
                            clinicalNote = "Pain well-controlled. Continue current analgesia schedule."
                        ),
                        SingleTriageAnswerOption(
                            text = "4 to 7 - Moderate, makes walking difficult but eases with rest",
                            resultingTier = SingleTriageTier.TIER_2_MONITOR,
                            clinicalNote = "Ensure doses are taken at regular intervals. Avoid strenuous activity."
                        ),
                        SingleTriageAnswerOption(
                            text = "8 to 10 - Sudden unbearable pain, rigid abdomen, vomiting",
                            resultingTier = SingleTriageTier.TIER_3_URGENT,
                            clinicalNote = "Acute abdomen / possible peritonitis or hematoma. Urgent care needed."
                        )
                    )
                )
            )
        )
    )

    const val sampleDischargeRaw = """ST. JUDE METROPOLITAN HOSPITAL - DISCHARGE SUMMARY
PATIENT: Eleanor Vance | DOB: 04/12/1980 | MRN: #84920
ATTENDING SURGEON: Dr. Sarah Jenkins, MD, FACS
PROCEDURE: Laparoscopic Appendectomy (Uncomplicated)
DATE OF SURGERY: Oct 18, 2026 | DISCHARGE DATE: Oct 19, 2026

POST-OPERATIVE MEDICATIONS PRESCRIBED:
1. Amoxicillin-Clavulanate 500 mg oral tablet
   Sig: Take 1 tablet by mouth twice daily (Every 12 hours) with meals for 7 days.
   Purpose: Antibiotic prophylaxis against surgical site infection.

2. Paracetamol (Acetaminophen) 650 mg oral tablet
   Sig: Take 1 tablet every 6 hours as needed for mild-to-moderate incision pain.
   Warning: Do not exceed 3,000 mg in any 24-hour period.

3. Ondansetron 4 mg oral disintegrating tablet
   Sig: Dissolve 1 tablet on tongue every 8 hours as needed for post-operative nausea.

FOLLOW-UP APPOINTMENT:
Metropolitan Surgical Associates - Suite 402 with Dr. Jenkins on Oct 25, 2026 at 10:30 AM."""
}

/* =========================================================================
 * 3. VIEWMODEL (With SQLite, Exact Alarms & Clean UX)
 * ========================================================================= */

enum class SingleAppScreen(val title: String) {
    DASHBOARD("Today"),
    ADD_MEDICINE("Add"),
    APPOINTMENTS("Appointments"),
    TRIAGE("Triage"),
    CAREGIVER("Care Team")
}

class SingleCareBridgeViewModel(application: Application) : AndroidViewModel(application) {
    private val db = CareBridgeDatabase.getInstance(application)

    var screen by mutableStateOf(SingleAppScreen.DASHBOARD)
    var patients by mutableStateOf<List<SinglePatientProfile>>(emptyList())
    var patient by mutableStateOf(SingleCareBridgeMockData.patient)
    var medications by mutableStateOf<List<SingleMedication>>(emptyList())
    var appointments by mutableStateOf(SingleCareBridgeMockData.appointments)
    var triageLogs by mutableStateOf<List<SingleTriageLogEntry>>(emptyList())
    var activeEscalation by mutableStateOf<SingleTriageLogEntry?>(null)
    var caregiverBanner by mutableStateOf<String?>(null)
    var contacts by mutableStateOf<List<CareBridgeContact>>(emptyList())

    // Interactive Dialog States
    var showAddPatientDialog by mutableStateOf(false)
    var showPatientListDialog by mutableStateOf(false)
    var editingMedication by mutableStateOf<SingleMedication?>(null)
    var medToDelete by mutableStateOf<SingleMedication?>(null)
    var selectedMedForReminder by mutableStateOf<SingleMedication?>(null)
    var showSettingsDialog by mutableStateOf(false)
    var showEditHotlineDialog by mutableStateOf(false)
    var showBatteryPrompt by mutableStateOf(false)
    var hasDismissedBatteryOptimizationPrompt by mutableStateOf(false)

    var doseLogs by mutableStateOf<List<DoseLogEntry>>(emptyList())
    var takenDoseSlots by mutableStateOf(setOf<String>())
    var paracetamolConfirmDialogOpen by mutableStateOf(false)
    var paracetamolWarningMessage by mutableStateOf<String?>(null)

    init {
        loadPersistedData()
        // Ensure background exact alarms are active for all scheduled medications
        medications.filter { !it.isAsNeeded && it.scheduledTimes.isNotEmpty() }.forEach {
            CareBridgeAlarmScheduler.scheduleMedicationReminders(application, it)
        }
        if (!hasDismissedBatteryOptimizationPrompt && !isIgnoringBatteryOptimizations(application)) {
            showBatteryPrompt = true
        }
    }

    fun loadPersistedData() {
        val savedPatients = db.getAllPatients()
        patients = if (savedPatients.isNotEmpty()) savedPatients else listOf(SingleCareBridgeMockData.patient)
        patient = db.getActivePatient() ?: patients.firstOrNull() ?: SingleCareBridgeMockData.patient

        val meds = db.getAllMedications()
        medications = if (meds.isNotEmpty()) meds else SingleCareBridgeMockData.medications

        val savedApts = db.getAllAppointments()
        appointments = if (savedApts.isNotEmpty()) savedApts else SingleCareBridgeMockData.appointments

        val logs = db.getAllTriageLogs()
        triageLogs = if (logs.isNotEmpty()) logs else SingleCareBridgeMockData.triageLogs

        activeEscalation = triageLogs.firstOrNull { it.escalationStatus == SingleEscalationStatus.ACTIVE_ALERT }
        doseLogs = db.getTakenDoseLogs()
        contacts = db.getAllContacts()

        // Populate taken slots from today's dose logs
        val todaySlots = mutableSetOf<String>()
        doseLogs.forEach { d ->
            if (d.timestamp.contains("Today") && d.action == "DOSE_LOGGED") {
                medications.forEach { m ->
                    if (m.name.equals(d.medName.split(" ").firstOrNull() ?: "", ignoreCase = true) ||
                        d.medName.contains(m.name, ignoreCase = true)
                    ) {
                        m.scheduledTimes.forEach { t ->
                            if (d.timestamp.contains(t) || d.action == "DOSE_LOGGED") {
                                todaySlots.add("${m.id}_$t")
                            }
                        }
                    }
                }
            }
        }
        if (todaySlots.isNotEmpty()) {
            takenDoseSlots = todaySlots
        }
    }

    fun scheduleAppointment(
        doctorName: String,
        clinicName: String,
        department: String,
        visitType: String,
        date: String,
        time: String,
        location: String,
        notes: String,
        symptomsOrReason: String,
        transportAssistance: Boolean
    ): SingleFollowUpVisit {
        val newApt = SingleFollowUpVisit(
            id = "apt-${System.currentTimeMillis() % 100000}",
            doctorName = doctorName,
            clinicName = clinicName,
            date = date,
            time = time,
            location = location,
            preparationNotes = if (notes.isBlank()) "Standard post-operative review. Bring current medication list." else notes,
            daysUntil = calculateDaysUntil(date),
            isCompleted = false,
            department = department,
            visitType = visitType,
            contactPhone = patient.surgicalClinicPhone,
            status = "Confirmed",
            symptomsOrReason = symptomsOrReason,
            transportAssistance = transportAssistance
        )
        db.upsertAppointment(newApt)
        appointments = db.getAllAppointments().ifEmpty { listOf(newApt) }
        caregiverBanner = "Appointment scheduled with $doctorName for $date at $time. Confirmed with hospital."
        return newApt
    }

    fun cancelAppointment(id: String) {
        db.deleteAppointment(id)
        appointments = db.getAllAppointments()
        caregiverBanner = "Appointment cancelled."
    }

    fun rescheduleAppointment(id: String, newDate: String, newTime: String) {
        val apt = appointments.firstOrNull { it.id == id } ?: return
        val updated = apt.copy(
            date = newDate,
            time = newTime,
            daysUntil = calculateDaysUntil(newDate),
            status = "Rescheduled"
        )
        db.upsertAppointment(updated)
        appointments = db.getAllAppointments()
        caregiverBanner = "Appointment rescheduled for $newDate at $newTime."
    }

    fun saveContact(contact: CareBridgeContact) {
        db.upsertContact(contact)
        contacts = db.getAllContacts()
    }

    fun deleteContact(id: String) {
        db.deleteContact(id)
        contacts = db.getAllContacts()
    }

    fun registerPatient(profile: SinglePatientProfile, makeActive: Boolean = true) {
        db.upsertPatient(profile, makeActive = makeActive)
        patients = db.getAllPatients()
        if (makeActive) {
            patient = profile
        }
        caregiverBanner = "Patient profile for ${profile.name} registered successfully."
    }

    fun switchPatient(patientId: String) {
        db.setActivePatient(patientId)
        val active = db.getActivePatient()
        if (active != null) {
            patient = active
            caregiverBanner = "Active patient switched to ${active.name}."
        }
    }

    fun deletePatient(patientId: String) {
        db.deletePatient(patientId)
        patients = db.getAllPatients()
        patient = db.getActivePatient() ?: patients.firstOrNull() ?: SingleCareBridgeMockData.patient
        caregiverBanner = "Patient profile removed."
    }

    fun getPrimaryCaregivers(): List<CareBridgeContact> {
        val primaries = contacts.filter { it.type == "CAREGIVER" && it.isPrimary }
        return if (primaries.isNotEmpty()) primaries else contacts.filter { it.type == "CAREGIVER" }
    }

    fun getEmergencyPhone(): String {
        return contacts.firstOrNull { it.type == "HOSPITAL" && it.isEmergency }?.phone
            ?: contacts.firstOrNull { it.type == "HOSPITAL" }?.phone
            ?: patient.hospitalHotline
    }

    fun toggleScheduledDose(medId: String, time: String) {
        val slotKey = "${medId}_$time"
        val isCurrentlyTaken = takenDoseSlots.contains(slotKey)
        val now = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
        val med = medications.find { it.id == medId } ?: return

        if (isCurrentlyTaken) {
            takenDoseSlots = takenDoseSlots - slotKey
            db.removeLatestDoseLog(medId)
        } else {
            takenDoseSlots = takenDoseSlots + slotKey
            db.insertDoseLog(
                medId = medId,
                medName = "${med.name} ${med.dosage}",
                dosage = med.dosage,
                action = "DOSE_LOGGED",
                timestamp = "Today, $now"
            )
        }
        doseLogs = db.getTakenDoseLogs()
    }

    fun triggerParacetamolDose(context: Context) {
        val warning = getParacetamolIntervalWarning(doseLogs)
        if (warning != null && warning.second) {
            paracetamolWarningMessage = warning.first
            paracetamolConfirmDialogOpen = true
        } else {
            executeParacetamolDose(context)
        }
    }

    fun executeParacetamolDose(context: Context) {
        val med = medications.find { it.name.contains("Paracetamol", ignoreCase = true) } ?: return
        logPrnDose(med)
        paracetamolConfirmDialogOpen = false
        paracetamolWarningMessage = null
        Toast.makeText(context, "Dose logged: Paracetamol 650 mg", Toast.LENGTH_SHORT).show()
    }

    fun logPrnDose(med: SingleMedication) {
        val now = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
        val timestamp = "Today, $now"
        db.updateMedicationStatus(med.id, SingleMedicationStatus.TAKEN, timestamp)
        db.insertDoseLog(
            medId = med.id,
            medName = med.name,
            dosage = med.dosage,
            action = "DOSE_LOGGED",
            timestamp = timestamp
        )
        medications = db.getAllMedications()
        doseLogs = db.getTakenDoseLogs()
    }

    fun updateMedicationReminderTimes(medId: String, newTimes: List<String>, context: Context) {
        db.updateMedicationTimes(medId, newTimes)
        medications = db.getAllMedications()
        val updatedMed = medications.find { it.id == medId }
        if (updatedMed != null) {
            CareBridgeAlarmScheduler.cancelMedicationReminders(context, medId)
            CareBridgeAlarmScheduler.scheduleMedicationReminders(context, updatedMed)
        }
        selectedMedForReminder = null
    }

    fun saveMedicine(
        name: String,
        dosage: String,
        instructions: String,
        times: List<String>,
        isAsNeeded: Boolean,
        editId: String? = null,
        context: Context
    ): SingleMedication {
        val id = editId ?: ("med-" + UUID.randomUUID().toString().take(8))
        val med = SingleMedication(
            id = id,
            name = name.trim(),
            dosage = if (dosage.isNotBlank()) dosage.trim() else "Standard",
            frequency = if (isAsNeeded) "As needed" else if (times.size == 1) "Once daily" else "${times.size}x daily",
            scheduledTimes = if (isAsNeeded) emptyList() else times,
            instructions = if (instructions.isNotBlank()) instructions.trim() else "Take as directed by doctor.",
            status = SingleMedicationStatus.PENDING,
            purpose = "Post-Surgical Care",
            isAsNeeded = isAsNeeded,
            maxDailyDoseMg = if (name.contains("Paracetamol", ignoreCase = true) || name.contains("Acetaminophen", ignoreCase = true)) 3000 else 0,
            doseUnitMg = if (name.contains("Paracetamol", ignoreCase = true)) 650 else 0
        )

        // 1. Cancel previous alarms if editing
        if (editId != null) {
            CareBridgeAlarmScheduler.cancelMedicationReminders(context, editId)
        }

        // 2. Upsert to SQLite single source of truth
        db.upsertMedication(med)

        // 3. Schedule alarms
        if (!isAsNeeded && times.isNotEmpty()) {
            CareBridgeAlarmScheduler.scheduleMedicationReminders(context, med)
        }

        // 4. Reload medications
        medications = db.getAllMedications()
        editingMedication = null
        return med
    }

    fun deleteMedication(medId: String, context: Context) {
        CareBridgeAlarmScheduler.cancelMedicationReminders(context, medId)
        db.deleteMedication(medId)
        medications = db.getAllMedications()
        medToDelete = null
    }

    fun addAllScannedMedicines(scannedMeds: List<SingleMedication>, context: Context) {
        scannedMeds.forEach { med ->
            db.upsertMedication(med)
            if (!med.isAsNeeded && med.scheduledTimes.isNotEmpty()) {
                CareBridgeAlarmScheduler.scheduleMedicationReminders(context, med)
            }
        }
        medications = db.getAllMedications()
    }

    fun updateHotlineNumbers(hotline: String, clinicPhone: String) {
        patient = patient.copy(hospitalHotline = hotline, surgicalClinicPhone = clinicPhone)
        showEditHotlineDialog = false
    }

    fun submitTriage(catTitle: String, opt: SingleTriageAnswerOption, context: Context): SingleTriageLogEntry {
        val now = "Today, " + SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
        val entry = SingleTriageLogEntry(
            id = "trg-" + UUID.randomUUID().toString().take(6),
            timestamp = now,
            primarySymptom = catTitle,
            specificFindings = listOf(opt.text),
            tier = opt.resultingTier,
            clinicalGuidance = opt.clinicalNote,
            actionTaken = when (opt.resultingTier) {
                SingleTriageTier.TIER_1_NORMAL -> "Self-care guidelines provided; continue normal recovery."
                SingleTriageTier.TIER_2_MONITOR -> "Home observation initiated. Re-check prompt scheduled for 4 hours."
                SingleTriageTier.TIER_3_URGENT -> "URGENT ESCALATION TRIGGERED. Immediate surgical hotline contact required."
            },
            escalationStatus = if (opt.resultingTier == SingleTriageTier.TIER_3_URGENT) SingleEscalationStatus.ACTIVE_ALERT else SingleEscalationStatus.RESOLVED,
            caregiverNotified = opt.resultingTier != SingleTriageTier.TIER_1_NORMAL
        )

        db.insertTriageLog(entry)
        triageLogs = db.getAllTriageLogs()

        if (opt.resultingTier == SingleTriageTier.TIER_3_URGENT) {
            activeEscalation = entry
            val primaryCaregivers = getPrimaryCaregivers()
            val cgNames = if (primaryCaregivers.isNotEmpty()) primaryCaregivers.joinToString(", ") { it.name } else patient.caregiver.name
            val cgPhones = if (primaryCaregivers.isNotEmpty()) primaryCaregivers.joinToString(", ") { it.phone } else patient.caregiver.phone
            caregiverBanner = "URGENT ALERT: Caregiver $cgNames ($cgPhones) has been notified via automated alert."
            CareBridgeNotificationHelper.showTriageNotification(context, patient.name, "$catTitle: ${opt.text}", true)
            if (primaryCaregivers.isNotEmpty()) {
                primaryCaregivers.forEach { cg ->
                    CareBridgeNotificationHelper.showCaregiverNotification(context, cg.name, "Automated alert dispatched to ${cg.name} (${cg.phone}).")
                }
            } else {
                CareBridgeNotificationHelper.showCaregiverNotification(context, patient.caregiver.name, "Automated alert dispatched to ${patient.caregiver.name}.")
            }
        } else if (opt.resultingTier == SingleTriageTier.TIER_2_MONITOR) {
            CareBridgeNotificationHelper.showTriageNotification(context, patient.name, "$catTitle: ${opt.text}", false)
        }

        return entry
    }

    fun resolveEscalation() {
        val curr = activeEscalation ?: return
        val now = "Today, " + SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
        db.resolveEscalation(curr.id, now)
        activeEscalation = null
        triageLogs = db.getAllTriageLogs()
    }

    fun resetDatabaseToDefaults(context: Context) {
        medications.forEach { CareBridgeAlarmScheduler.cancelMedicationReminders(context, it.id) }
        db.resetToDefaults()
        loadPersistedData()
        activeEscalation = null
        caregiverBanner = null
        medications.filter { !it.isAsNeeded && it.scheduledTimes.isNotEmpty() }.forEach {
            CareBridgeAlarmScheduler.scheduleMedicationReminders(context, it)
        }
    }
}
/* =========================================================================
 * 5. COMPOSABLE STYLES, THEME & HELPERS
 * ========================================================================= */

val CareNavy      = Color(0xFF0F172A)
val CareTealBrand = Color(0xFF0F766E)
val CareTurquoise = Color(0xFF2DD4BF)
val CareTeal      = Color(0xFF0F766E)
val CareTealDark  = Color(0xFF115E59)
val CareTealBg    = Color(0xFFCCFBF1)
val CareTealLight = Color(0xFFCCFBF1)
val CareGreen     = Color(0xFF0F766E)
val CareGreenBg   = Color(0xFFD1FAE5)
val CareAmber     = Color(0xFFD97706)
val CareAmberBg   = Color(0xFFFEF3C7)
val CareRed       = Color(0xFFDC2626)
val CareRedBg     = Color(0xFFFEE2E2)
val CareSlate50   = Color(0xFFF6F8FA)
val CareSlate100  = Color(0xFFF1F5F9)
val CareBorder    = Color(0xFFE2E8F0)
val CareWhite     = Color(0xFFFFFFFF)

fun appDial(context: Context, number: String) {
    try {
        val clean = number.replace(Regex("[^0-9+]"), "")
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")))
    } catch (_: Exception) {}
}

private fun daysBetweenFromToday(dateStr: String, defaultDays: Int, minDays: Int, reverse: Boolean = false): Int {
    return try {
        val sdf = SimpleDateFormat("MMM dd, yyyy", Locale.US)
        val parsedDate = sdf.parse(dateStr) ?: return defaultDays
        val calNow = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val calTarget = Calendar.getInstance().apply {
            time = parsedDate
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val diffMillis = if (reverse) calNow.timeInMillis - calTarget.timeInMillis else calTarget.timeInMillis - calNow.timeInMillis
        val days = (diffMillis / (1000 * 60 * 60 * 24)).toInt()
        maxOf(minDays, days)
    } catch (_: Exception) {
        defaultDays
    }
}

fun calculateDaysPostDischarge(dischargeDateStr: String): Int =
    daysBetweenFromToday(dischargeDateStr, defaultDays = 5, minDays = 1, reverse = true)

fun calculateDaysUntil(dateStr: String): Int =
    daysBetweenFromToday(dateStr, defaultDays = 2, minDays = 0, reverse = false)

fun getParacetamolIntervalWarning(doseLogs: List<DoseLogEntry>): Pair<String, Boolean>? {
    val latest = doseLogs.firstOrNull {
        it.medName.contains("Paracetamol", ignoreCase = true) &&
        it.action == "DOSE_LOGGED" &&
        it.timestamp.contains("Today")
    } ?: return null

    return try {
        val timePart = latest.timestamp.replace("Today,", "").trim()
        val sdf = SimpleDateFormat("h:mm a", Locale.US)
        val doseDate = sdf.parse(timePart) ?: return null
        val calDose = Calendar.getInstance().apply {
            val dCal = Calendar.getInstance().apply { time = doseDate }
            set(Calendar.HOUR_OF_DAY, dCal.get(Calendar.HOUR_OF_DAY))
            set(Calendar.MINUTE, dCal.get(Calendar.MINUTE))
            set(Calendar.SECOND, 0)
        }
        val calNow = Calendar.getInstance()
        val diffMillis = calNow.timeInMillis - calDose.timeInMillis
        val diffHours = diffMillis / (1000 * 60 * 60.0)

        if (diffHours in 0.0..6.0) {
            val safeNextCal = Calendar.getInstance().apply {
                timeInMillis = calDose.timeInMillis + (6 * 60 * 60 * 1000L)
            }
            val nextSafeStr = SimpleDateFormat("h:mm a", Locale.US).format(safeNextCal.time)
            val hoursElapsed = diffHours.toInt()
            val minsElapsed = ((diffHours - hoursElapsed) * 60).toInt()
            val elapsedText = if (hoursElapsed > 0) "${hoursElapsed}h ${minsElapsed}m" else "${minsElapsed}m"
            Pair("Last taken $elapsedText ago ($timePart). Wait 6 hours between doses (Next safe dose at $nextSafeStr).", true)
        } else {
            Pair("Safe to take if incision pain is above 4/10 (> 6h since last dose).", false)
        }
    } catch (_: Exception) {
        null
    }
}

fun isIgnoringBatteryOptimizations(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        pm?.isIgnoringBatteryOptimizations(context.packageName) ?: true
    } else {
        true
    }
}

fun requestBatteryOptimizationExemption(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        try {
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            try {
                val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                context.startActivity(intent)
            } catch (_: Exception) {}
        }
    }
}

fun openExactAlarmSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        try {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
            context.startActivity(intent)
        }
    }
}

/* =========================================================================
 * 6. CORE APP ROOT & SCAFFOLD (5-TAB NAVIGATION & LIGHT THEME)
 * ========================================================================= */

@Composable
fun CareBridgeSingleAppRoot(vm: SingleCareBridgeViewModel = viewModel()) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            NavigationBar(
                containerColor = Color.White,
                tonalElevation = 0.dp,
                modifier = Modifier.border(BorderStroke(1.dp, CareBorder))
            ) {
                listOf(
                    SingleAppScreen.DASHBOARD to Icons.Default.GridView,
                    SingleAppScreen.ADD_MEDICINE to Icons.Default.AddCircle,
                    SingleAppScreen.APPOINTMENTS to Icons.Default.CalendarMonth,
                    SingleAppScreen.TRIAGE to Icons.Outlined.Shield,
                    SingleAppScreen.CAREGIVER to Icons.Outlined.People
                ).forEach { (scr, icon) ->
                    val sel = vm.screen == scr
                    NavigationBarItem(
                        selected = sel,
                        onClick = {
                            if (scr == SingleAppScreen.ADD_MEDICINE && vm.screen != SingleAppScreen.ADD_MEDICINE) {
                                vm.editingMedication = null
                            }
                            vm.screen = scr
                        },
                        icon = {
                            Icon(
                                imageVector = icon,
                                contentDescription = scr.title,
                                tint = if (sel) CareTealBrand else Color(0xFF64748B),
                                modifier = Modifier.size(24.dp)
                            )
                        },
                        label = {
                            Text(
                                text = scr.title,
                                fontSize = 11.sp,
                                maxLines = 1,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                color = if (sel) CareTealBrand else Color(0xFF64748B)
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = Color.Transparent
                        )
                    )
                }
            }
        }
    ) { pad ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .background(CareSlate50)
        ) {
            when (vm.screen) {
                SingleAppScreen.DASHBOARD -> SingleDashboardView(
                    vm = vm,
                    onNavigateToAdd = {
                        vm.editingMedication = null
                        vm.screen = SingleAppScreen.ADD_MEDICINE
                    }
                )
                SingleAppScreen.ADD_MEDICINE -> SingleAddMedicineView(vm, snackbarHostState)
                SingleAppScreen.APPOINTMENTS -> SingleAppointmentsView(vm, snackbarHostState)
                SingleAppScreen.TRIAGE -> SingleTriageView(vm)
                SingleAppScreen.CAREGIVER -> SingleCareTeamView(vm)
            }
        }
    }

    // Modal: Delete Medication Confirmation Dialog
    vm.medToDelete?.let { med ->
        AlertDialog(
            onDismissRequest = { vm.medToDelete = null },
            title = {
                Text("Delete ${med.name}?", fontWeight = FontWeight.Bold, color = CareNavy)
            },
            text = {
                Text(
                    "Are you sure you want to delete ${med.name}? This will remove it from your schedule and cancel all reminder alarms.",
                    fontSize = 14.sp,
                    color = Color(0xFF475569)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val name = med.name
                        vm.deleteMedication(med.id, context)
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("Deleted $name")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CareRed)
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { vm.medToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Modal: One-Time Battery Optimization Prompt
    if (vm.showBatteryPrompt) {
        AlertDialog(
            onDismissRequest = {
                vm.showBatteryPrompt = false
                vm.hasDismissedBatteryOptimizationPrompt = true
            },
            title = {
                Text("Allow Background Reminders", fontWeight = FontWeight.Bold, color = CareNavy)
            },
            text = {
                Text(
                    "To ensure medication alarms sound reliably even when your phone is asleep or the app is closed, please allow CareBridge to run in the background without battery restrictions.",
                    fontSize = 14.sp,
                    color = Color(0xFF475569)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.showBatteryPrompt = false
                        vm.hasDismissedBatteryOptimizationPrompt = true
                        requestBatteryOptimizationExemption(context)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CareTealBrand)
                ) {
                    Text("Allow", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = {
                    vm.showBatteryPrompt = false
                    vm.hasDismissedBatteryOptimizationPrompt = true
                }) {
                    Text("Later")
                }
            }
        )
    }

    // Modal: Reminder Times Configurator
    vm.selectedMedForReminder?.let { med ->
        ReminderTimesDialog(
            medication = med,
            onDismiss = { vm.selectedMedForReminder = null },
            onSave = { updatedTimes ->
                vm.updateMedicationReminderTimes(med.id, updatedTimes, context)
            }
        )
    }

    // Modal: Settings & Diagnostics (Hidden from main screen)
    if (vm.showSettingsDialog) {
        SettingsAndDiagnosticsDialog(
            vm = vm,
            onDismiss = { vm.showSettingsDialog = false }
        )
    }

    // Modal: Edit Hotline Phone Numbers
    if (vm.showEditHotlineDialog) {
        EditHotlineDialog(
            vm = vm,
            onDismiss = { vm.showEditHotlineDialog = false }
        )
    }

    // Modal: Paracetamol 6-Hour Interval Safety Warning
    if (vm.paracetamolConfirmDialogOpen) {
        AlertDialog(
            onDismissRequest = { vm.paracetamolConfirmDialogOpen = false },
            title = {
                Text("6-Hour Interval Warning", fontWeight = FontWeight.Bold, color = CareNavy)
            },
            text = {
                Text(
                    text = vm.paracetamolWarningMessage
                        ?: "Paracetamol doses should be spaced at least 6 hours apart to protect your liver. Are you sure you want to log this dose now?",
                    fontSize = 13.sp,
                    color = Color(0xFF334155)
                )
            },
            confirmButton = {
                Button(
                    onClick = { vm.executeParacetamolDose(context) },
                    colors = ButtonDefaults.buttonColors(containerColor = CareTealBrand)
                ) {
                    Text("Log Dose Anyway", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { vm.paracetamolConfirmDialogOpen = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Modal: Register New Patient Dialog
    if (vm.showAddPatientDialog) {
        AddPatientDialog(
            vm = vm,
            onDismiss = { vm.showAddPatientDialog = false }
        )
    }

    // Modal: Patient List & Switcher Dialog
    if (vm.showPatientListDialog) {
        PatientSwitcherDialog(
            vm = vm,
            onDismiss = { vm.showPatientListDialog = false }
        )
    }
}

/* =========================================================================
 * 7. SCREEN 1: TODAY RECOVERY DASHBOARD
 * ========================================================================= */

data class SingleScheduledDoseSlot(
    val med: SingleMedication,
    val time: String,
    val slotKey: String,
    val isTaken: Boolean
)

@Composable
fun SingleDashboardView(
    vm: SingleCareBridgeViewModel,
    onNavigateToAdd: () -> Unit
) {
    val context = LocalContext.current
    val dayCount = calculateDaysPostDischarge(vm.patient.dischargeDate)
    val firstName = vm.patient.name.split(" ").firstOrNull() ?: "there"
    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when (hour) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    val scheduledMeds = vm.medications.filter { !it.isAsNeeded }
    val asNeededMeds = vm.medications.filter { it.isAsNeeded }

    val allScheduledSlots = remember(vm.medications, vm.takenDoseSlots) {
        val slots = mutableListOf<SingleScheduledDoseSlot>()
        scheduledMeds.forEach { med ->
            if (med.scheduledTimes.isEmpty()) {
                slots.add(
                    SingleScheduledDoseSlot(
                        med = med,
                        time = "No time set",
                        slotKey = "${med.id}_notime",
                        isTaken = false
                    )
                )
            } else {
                med.scheduledTimes.forEach { timeStr ->
                    val key = "${med.id}_$timeStr"
                    slots.add(
                        SingleScheduledDoseSlot(
                            med = med,
                            time = timeStr,
                            slotKey = key,
                            isTaken = vm.takenDoseSlots.contains(key)
                        )
                    )
                }
            }
        }
        slots
    }

    val totalDoses = allScheduledSlots.size
    val completedCount = allScheduledSlots.count { it.isTaken }

    // Paracetamol usage today
    val paracetamolLogsToday = vm.doseLogs.filter {
        it.medName.contains("Paracetamol", ignoreCase = true) &&
        it.action == "DOSE_LOGGED" &&
        it.timestamp.contains("Today")
    }
    val paracetamolMgUsed = paracetamolLogsToday.size * 650

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Simple Title Row on clean light background (24sp bold)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "$greeting, $firstName",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = CareNavy
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Day $dayCount • ${vm.patient.pathway}",
                        fontSize = 13.sp,
                        color = Color(0xFF475569),
                        fontWeight = FontWeight.Medium
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { vm.showAddPatientDialog = true },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Add Patient",
                            tint = CareTealBrand,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    IconButton(
                        onClick = { vm.showSettingsDialog = true },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // 2. Active Patient Profile & Switcher Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, CareBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = CareTealLight,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                val initials = vm.patient.name.split(" ")
                                    .mapNotNull { it.firstOrNull()?.toString() }
                                    .take(2).joinToString("")
                                Text(
                                    text = if (initials.isNotEmpty()) initials else "PT",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = CareTealBrand
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = vm.patient.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = CareNavy
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color(0xFFF1F5F9)
                                ) {
                                    Text(
                                        text = "${vm.patient.age} yrs",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF475569),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "MRN: ${vm.patient.id} • ${vm.patient.surgeryType}",
                                fontSize = 12.sp,
                                color = Color(0xFF64748B),
                                maxLines = 1
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = Color(0xFFF1F5F9), thickness = 1.dp)
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { vm.showAddPatientDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = CareTealBrand),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add Patient", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = { vm.showPatientListDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            border = BorderStroke(1.dp, CareBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(imageVector = Icons.Default.People, contentDescription = null, tint = CareNavy, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Patients (${vm.patients.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = CareNavy)
                        }
                    }
                }
            }
        }

        // Actionable Red Emergency Escalation Banner (STRICTLY when active)
        vm.activeEscalation?.let { esc ->
            item {
                Surface(
                    color = CareRedBg,
                    modifier = Modifier.fillMaxWidth().border(1.dp, CareRed, RoundedCornerShape(16.dp)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.Warning, contentDescription = null, tint = CareRed, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Tier 3 Urgent Care Needed",
                                fontWeight = FontWeight.Bold,
                                color = CareRed,
                                fontSize = 13.sp
                            )
                        }
                        Text(
                            text = "${esc.primarySymptom}: ${esc.specificFindings.joinToString(", ")}",
                            fontWeight = FontWeight.Bold,
                            color = CareNavy,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                        Text(
                            text = esc.clinicalGuidance,
                            color = Color(0xFF334155),
                            fontSize = 12.sp,
                            modifier = Modifier.padding(top = 2.dp, bottom = 8.dp)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { appDial(context, vm.getEmergencyPhone()) },
                                colors = ButtonDefaults.buttonColors(containerColor = CareRed),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Call Hotline Now", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { vm.resolveEscalation() },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Mark Resolved", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        // Caregiver SMS Toast Banner (if any)
        vm.caregiverBanner?.let { banner ->
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = CareGreenBg),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFFA7F3D0))
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.SendToMobile, contentDescription = null, tint = CareTealBrand)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(banner, color = Color(0xFF065F46), fontSize = 12.sp, modifier = Modifier.weight(1f))
                        IconButton(onClick = { vm.caregiverBanner = null }, modifier = Modifier.size(24.dp)) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // 2. Progress Summary Card
        if (totalDoses > 0) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                        Text(
                            text = "$completedCount of $totalDoses done today",
                            fontSize = 13.sp,
                            color = Color(0xFF94A3B8),
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (completedCount >= totalDoses) {
                                "All done for today"
                            } else {
                                val nextSlot = allScheduledSlots.firstOrNull { !it.isTaken }
                                if (nextSlot != null) "Next: ${nextSlot.med.name} at ${nextSlot.time}" else "Next dose scheduled"
                            },
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color(0xFF334155))
                        ) {
                            val progressFrac = if (totalDoses > 0) (completedCount.toFloat() / totalDoses.toFloat()).coerceIn(0f, 1f) else 0f
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progressFrac)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(CareTurquoise)
                            )
                        }
                    }
                }
            }
        }

        // 3. Section: Scheduled
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Scheduled",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = CareNavy
                )
                OutlinedButton(
                    onClick = onNavigateToAdd,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CareTealBrand)
                ) {
                    Text("+ Add", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = CareTealBrand)
                }
            }
        }

        // Empty state when no medicines exist at all
        if (scheduledMeds.isEmpty() && asNeededMeds.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, CareBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "No medicines yet. Tap + Add",
                            fontSize = 16.sp,
                            color = Color(0xFF475569),
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = onNavigateToAdd,
                            colors = ButtonDefaults.buttonColors(containerColor = CareTealBrand),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Add medicine", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else if (scheduledMeds.isEmpty()) {
            item {
                Text("No scheduled medicines.", fontSize = 14.sp, color = Color(0xFF64748B))
            }
        } else {
            // Render ONE CARD PER DOSE TIME
            items(allScheduledSlots, key = { it.slotKey }) { slot ->
                val med = slot.med
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            // Tap card to edit
                            vm.editingMedication = med
                            vm.screen = SingleAppScreen.ADD_MEDICINE
                        },
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, CareBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (slot.isTaken) CareTealBrand else Color.White)
                                .border(1.dp, if (slot.isTaken) CareTealBrand else Color(0xFF94A3B8), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (slot.isTaken) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Notifications,
                                    contentDescription = null,
                                    tint = CareTealBrand,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${med.name} ${med.dosage}",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = CareNavy
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (slot.isTaken) "${slot.time} · Taken" else "${slot.time} · Reminder on",
                                fontSize = 13.sp,
                                color = if (slot.isTaken) Color(0xFF64748B) else CareTealBrand,
                                fontWeight = if (slot.isTaken) FontWeight.Normal else FontWeight.Medium
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (slot.isTaken) {
                                Button(
                                    onClick = { vm.toggleScheduledDose(med.id, slot.time) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5F9)),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = "Undo",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = CareNavy
                                    )
                                }
                            } else {
                                Button(
                                    onClick = { vm.toggleScheduledDose(med.id, slot.time) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = CareTealBrand),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = "Take",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                            IconButton(
                                onClick = { vm.medToDelete = med },
                                modifier = Modifier.size(36.dp).padding(start = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Delete",
                                    tint = Color(0xFF94A3B8),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Section: As needed · no alarms
        if (asNeededMeds.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "As needed",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = CareNavy
                    )
                    Text(
                        text = " · no alarms",
                        fontSize = 13.sp,
                        color = Color(0xFF64748B)
                    )
                }
            }

            items(asNeededMeds, key = { it.id }) { med ->
                val isParacetamol = med.name.contains("Paracetamol", ignoreCase = true) || med.name.contains("Acetaminophen", ignoreCase = true)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            vm.editingMedication = med
                            vm.screen = SingleAppScreen.ADD_MEDICINE
                        },
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, CareBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${med.name} ${med.dosage}",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CareNavy
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                if (isParacetamol) {
                                    val usedFormatted = String.format(Locale.US, "%,d", paracetamolMgUsed)
                                    Text(
                                        text = "$usedFormatted of 3,000 mg used today",
                                        fontSize = 13.sp,
                                        color = Color(0xFF64748B)
                                    )
                                } else {
                                    Text(
                                        text = med.instructions.ifBlank { "Take as needed" },
                                        fontSize = 13.sp,
                                        color = Color(0xFF64748B)
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedButton(
                                    onClick = {
                                        if (isParacetamol) {
                                            vm.triggerParacetamolDose(context)
                                        } else {
                                            vm.logPrnDose(med)
                                            Toast.makeText(context, "Dose logged: ${med.name}", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.5.dp, CareTealBrand),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = "Take",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = CareTealBrand
                                    )
                                }
                                IconButton(
                                    onClick = { vm.medToDelete = med },
                                    modifier = Modifier.size(36.dp).padding(start = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Delete",
                                        tint = Color(0xFF94A3B8),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        if (isParacetamol) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(2.5.dp))
                                    .background(Color(0xFFE2E8F0))
                            ) {
                                val frac = (paracetamolMgUsed.toFloat() / 3000f).coerceIn(0f, 1f)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(frac)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(2.5.dp))
                                        .background(CareTealBrand)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. CTA: Check my symptoms
        item {
            Spacer(modifier = Modifier.height(2.dp))
            OutlinedButton(
                onClick = { vm.screen = SingleAppScreen.TRIAGE },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(26.dp),
                border = BorderStroke(1.5.dp, CareTealBrand),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CareTealBrand)
            ) {
                Text(
                    text = "Check my symptoms",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = CareTealBrand
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // Hidden Debug Section (behind BuildConfig.DEBUG)
        if (com.carebridge.app.BuildConfig.DEBUG) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CareBorder)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Debug: Test Notifications",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF64748B)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val med = vm.medications.firstOrNull() ?: SingleCareBridgeMockData.medications.first()
                                    CareBridgeNotificationHelper.showMedNotification(context, med.name, med.dosage, med.instructions)
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("Test Med Alarm", fontSize = 11.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    val opt = SingleTriageAnswerOption("Fever spiked to 101.5°F", SingleTriageTier.TIER_3_URGENT, "Surgeon alert")
                                    vm.submitTriage("Temperature & Fever", opt, context)
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("Test Urgent Alert", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

/* =========================================================================
 * 8. SCREEN 2: ADD MEDICINE (Manual Entry Form & Scan Discharge Paper)
 * ========================================================================= */

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SingleAddMedicineView(
    vm: SingleCareBridgeViewModel,
    snackbarHostState: SnackbarHostState
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val editing = vm.editingMedication

    var medName by remember(editing) { mutableStateOf(editing?.name ?: "") }
    var dose by remember(editing) { mutableStateOf(editing?.dosage ?: "") }
    var instructions by remember(editing) { mutableStateOf(editing?.instructions ?: "") }
    var reminderTimes by remember(editing) {
        mutableStateOf(if (editing != null) editing.scheduledTimes else listOf("8:00 AM", "8:00 PM"))
    }
    var isAsNeeded by remember(editing) { mutableStateOf(editing?.isAsNeeded ?: false) }
    var showTimePicker by remember { mutableStateOf(false) }

    // Scan state
    var isScanning by remember { mutableStateOf(false) }
    var detectedMeds by remember { mutableStateOf<List<SingleMedication>?>(null) }
    var rawScannedText by remember { mutableStateOf<String?>(null) }
    var showRawText by remember { mutableStateOf(false) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bmp ->
        if (bmp != null) {
            isScanning = true
            CareBridgeDocumentScanner.processBitmap(
                bitmap = bmp,
                onSuccess = { text ->
                    isScanning = false
                    rawScannedText = text
                    detectedMeds = CareBridgeDocumentScanner.parseDischargeText(text)
                },
                onError = {
                    isScanning = false
                    Toast.makeText(context, "Scanning failed, please try again", Toast.LENGTH_SHORT).show()
                }
            )
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                isScanning = true
                CareBridgeDocumentScanner.processBitmap(
                    bitmap = bmp,
                    onSuccess = { text ->
                        isScanning = false
                        rawScannedText = text
                        detectedMeds = CareBridgeDocumentScanner.parseDischargeText(text)
                    },
                    onError = {
                        isScanning = false
                        Toast.makeText(context, "Scanning failed, please try again", Toast.LENGTH_SHORT).show()
                    }
                )
            } catch (_: Exception) {
                isScanning = false
                Toast.makeText(context, "Could not open image", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CareSlate50),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Simple title row (24sp bold)
        item {
            Text(
                text = if (editing != null) "Edit medicine" else "Add medicine",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = CareNavy
            )
        }

        // Section A (top): manual form in one rounded card (16dp corners, 16dp padding, 12dp spacing)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, CareBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Medicine name (required)
                    Column {
                        Text(
                            text = "Medicine name",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = CareNavy
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = medName,
                            onValueChange = { medName = it },
                            placeholder = { Text("e.g. Amoxicillin", color = Color(0xFF94A3B8)) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CareTealBrand,
                                unfocusedBorderColor = Color(0xFFCBD5E1),
                                focusedContainerColor = Color.White,
                                unfocusedContainerColor = Color.White
                            )
                        )
                    }

                    // Dose
                    Column {
                        Text(
                            text = "Dose",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = CareNavy
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = dose,
                            onValueChange = { dose = it },
                            placeholder = { Text("e.g. 500 mg", color = Color(0xFF94A3B8)) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CareTealBrand,
                                unfocusedBorderColor = Color(0xFFCBD5E1),
                                focusedContainerColor = Color.White,
                                unfocusedContainerColor = Color.White
                            )
                        )
                    }

                    // Instructions (optional)
                    Column {
                        Text(
                            text = "Instructions (optional)",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = CareNavy
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = instructions,
                            onValueChange = { instructions = it },
                            placeholder = { Text("e.g. Take with a full meal and water", color = Color(0xFF94A3B8)) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CareTealBrand,
                                unfocusedBorderColor = Color(0xFFCBD5E1),
                                focusedContainerColor = Color.White,
                                unfocusedContainerColor = Color.White
                            )
                        )
                    }

                    // Reminder times
                    if (!isAsNeeded) {
                        Column {
                            Text(
                                text = "Reminder times",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = CareNavy
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            // Chips row
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                reminderTimes.forEach { timeStr ->
                                    Surface(
                                        color = Color(0xFFCCFBF1),
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.clickable {
                                            reminderTimes = reminderTimes.filter { it != timeStr }
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "$timeStr ×",
                                                color = CareTealBrand,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 13.sp
                                            )
                                        }
                                    }
                                }
                                Surface(
                                    color = Color.Transparent,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, CareTealBrand),
                                    modifier = Modifier.clickable { showTimePicker = true }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "+ Add time",
                                            color = CareTealBrand,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // As needed (no reminder) toggle
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "As needed (no reminder)",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = CareNavy
                        )
                        Switch(
                            checked = isAsNeeded,
                            onCheckedChange = { isAsNeeded = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = CareTealBrand
                            )
                        )
                    }

                    // Primary button: Save medicine (full width, 52dp, teal #0F766E, white text)
                    Button(
                        onClick = {
                            if (medName.isNotBlank()) {
                                vm.saveMedicine(
                                    name = medName,
                                    dosage = dose,
                                    instructions = instructions,
                                    times = reminderTimes,
                                    isAsNeeded = isAsNeeded,
                                    editId = editing?.id,
                                    context = context
                                )
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(if (editing != null) "Medicine updated" else "Medicine added")
                                }
                                vm.screen = SingleAppScreen.DASHBOARD
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CareTealBrand,
                            disabledContainerColor = CareTealBrand.copy(alpha = 0.4f)
                        ),
                        enabled = medName.isNotBlank()
                    ) {
                        Text(
                            text = "Save medicine",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Section B (below): single outlined row "Scan discharge paper" with two buttons: Camera and Gallery
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, CareBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column {
                        Text(
                            text = "Scan discharge paper",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = CareNavy
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Add medicines from a photo instead of typing",
                            fontSize = 13.sp,
                            color = Color(0xFF475569)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = { cameraLauncher.launch(null) },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, CareTealBrand),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CareTealBrand)
                        ) {
                            Text("Camera", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = CareTealBrand)
                        }
                        OutlinedButton(
                            onClick = { galleryLauncher.launch("image/*") },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, CareTealBrand),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CareTealBrand)
                        ) {
                            Text("Gallery", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = CareTealBrand)
                        }
                    }

                    if (isScanning) {
                        Text(
                            text = "Scanning document...",
                            fontSize = 13.sp,
                            color = CareTealBrand,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Detected medicines list
                    detectedMeds?.let { list ->
                        if (list.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Found ${list.size} medicines:",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = CareNavy
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                list.forEach { m ->
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, CareBorder)
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text("${m.name} ${m.dosage}", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = CareNavy)
                                            if (m.instructions.isNotBlank()) {
                                                Text(m.instructions, fontSize = 12.sp, color = Color(0xFF475569))
                                            }
                                            Text(
                                                if (m.isAsNeeded) "As needed" else "Times: ${m.scheduledTimes.joinToString(", ")}",
                                                fontSize = 12.sp,
                                                color = CareTealBrand,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    vm.addAllScannedMedicines(list, context)
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar("Added ${list.size} medicines")
                                    }
                                    vm.screen = SingleAppScreen.DASHBOARD
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = CareTealBrand)
                            ) {
                                Text("Add all to my medicines", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                        } else {
                            Text("No medications identified in document.", fontSize = 13.sp, color = Color(0xFF64748B))
                        }
                    }

                    // Collapsed scanned text
                    rawScannedText?.let { raw ->
                        TextButton(
                            onClick = { showRawText = !showRawText },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(
                                text = if (showRawText) "Hide scanned text" else "View scanned text",
                                fontSize = 13.sp,
                                color = CareTealBrand
                            )
                        }
                        if (showRawText) {
                            Surface(
                                color = Color(0xFFF1F5F9),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = raw,
                                    fontSize = 11.sp,
                                    color = Color(0xFF334155),
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Material 3 TimePicker Dialog
    if (showTimePicker) {
        ReminderTimePickerDialog(
            onDismiss = { showTimePicker = false },
            onTimeSelected = { hour, minute ->
                val cal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, hour)
                    set(Calendar.MINUTE, minute)
                }
                val formatted = SimpleDateFormat("h:mm a", Locale.US).format(cal.time)
                if (!reminderTimes.contains(formatted)) {
                    reminderTimes = reminderTimes + formatted
                }
                showTimePicker = false
            }
        )
    }
}

/* =========================================================================
 * 9. TIME PICKER & REMINDER DIALOGS
 * ========================================================================= */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderTimesDialog(
    medication: SingleMedication,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit
) {
    var times by remember { mutableStateOf(medication.scheduledTimes) }
    var showTimePicker by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)),
            color = CareWhite
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Reminder Times",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    color = CareNavy
                )
                Text(
                    text = "${medication.name} (${medication.dosage})",
                    fontSize = 13.sp,
                    color = Color.Gray,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                if (times.isEmpty()) {
                    Text(
                        text = "No custom reminder times set yet.",
                        fontSize = 12.sp,
                        color = Color.Gray,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        times.forEachIndexed { idx, timeStr ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(CareSlate100)
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(imageVector = Icons.Default.AccessTime, contentDescription = null, tint = CareTealBrand, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(timeStr, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = CareNavy)
                                }
                                IconButton(
                                    onClick = { times = times.filterIndexed { i, _ -> i != idx } },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete", tint = Color.Gray, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedButton(
                    onClick = { showTimePicker = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, CareTealBrand),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CareTealBrand)
                ) {
                    Icon(imageVector = Icons.Default.AddAlarm, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("+ Add Reminder Time", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onSave(times) },
                        colors = ButtonDefaults.buttonColors(containerColor = CareTealBrand),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Save Changes", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Cancel")
                    }
                }
            }
        }
    }

    if (showTimePicker) {
        ReminderTimePickerDialog(
            onDismiss = { showTimePicker = false },
            onTimeSelected = { hour, minute ->
                val cal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, hour)
                    set(Calendar.MINUTE, minute)
                }
                val formatted = SimpleDateFormat("h:mm a", Locale.US).format(cal.time)
                times = times + formatted
                showTimePicker = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderTimePickerDialog(
    initialHour: Int = 8,
    initialMinute: Int = 0,
    onDismiss: () -> Unit,
    onTimeSelected: (hour: Int, minute: Int) -> Unit
) {
    val timeState = rememberTimePickerState(
        initialHour = initialHour,
        initialMinute = initialMinute,
        is24Hour = false
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                onClick = { onTimeSelected(timeState.hour, timeState.minute) },
                colors = ButtonDefaults.buttonColors(containerColor = CareTealBrand)
            ) {
                Text("Select", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        title = {
            Text("Select Dose Time", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = CareNavy)
        },
        text = {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TimePicker(state = timeState)
            }
        }
    )
}

/* =========================================================================
 * 10. EDIT HOTLINE DIALOG
 * ========================================================================= */

@Composable
fun EditHotlineDialog(
    vm: SingleCareBridgeViewModel,
    onDismiss: () -> Unit
) {
    var hotline by remember { mutableStateOf(vm.patient.hospitalHotline) }
    var clinic by remember { mutableStateOf(vm.patient.surgicalClinicPhone) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Edit Care Contacts", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = CareNavy)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = hotline,
                    onValueChange = { hotline = it },
                    label = { Text("Hospital 24/7 Hotline") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = clinic,
                    onValueChange = { clinic = it },
                    label = { Text("Surgical Clinic Phone") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { vm.updateHotlineNumbers(hotline, clinic) },
                colors = ButtonDefaults.buttonColors(containerColor = CareTealBrand)
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

/* =========================================================================
 * 11. SETTINGS & DIAGNOSTICS DIALOG
 * ========================================================================= */

@Composable
fun SettingsAndDiagnosticsDialog(
    vm: SingleCareBridgeViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)),
            color = CareWhite
        ) {
            LazyColumn(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Settings & Diagnostics", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = CareNavy)
                        IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = null)
                        }
                    }
                    Text("Developer testing and device reliability settings", fontSize = 12.sp, color = Color.Gray)
                    Spacer(modifier = Modifier.height(4.dp))
                    HorizontalDivider()
                }

                item {
                    Text("Test Notifications", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = CareNavy)
                    Text("Test real heads-up system notifications with sounds and actionable buttons.", fontSize = 11.sp, color = Color(0xFF64748B))
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val med = vm.medications.firstOrNull() ?: SingleCareBridgeMockData.medications.first()
                                CareBridgeNotificationHelper.showMedNotification(context, med.name, med.dosage, med.instructions)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CareTealBrand),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Med Reminder", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = {
                                val opt = SingleTriageAnswerOption("Fever spiked to 101.5°F", SingleTriageTier.TIER_3_URGENT, "Surgeon alert")
                                vm.submitTriage("Temperature & Fever", opt, context)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CareRed),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Tier 3 Alert", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Phone Background Settings", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = CareNavy)
                    Text("On Oppo, Vivo, Realme, Xiaomi devices, configure background running so alarms are not suppressed.", fontSize = 11.sp, color = Color(0xFF64748B))
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { requestBatteryOptimizationExemption(context) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Battery Settings", fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = { openExactAlarmSettings(context) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Exact Alarms", fontSize = 11.sp)
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Contact Numbers", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = CareNavy)
                    Button(
                        onClick = {
                            onDismiss()
                            vm.showEditHotlineDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CareSlate100),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Edit Hotline & Clinic Numbers", color = CareNavy, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Database Baseline", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = CareNavy)
                    OutlinedButton(
                        onClick = {
                            vm.resetDatabaseToDefaults(context)
                            Toast.makeText(context, "SQLite database reset to clean baseline", Toast.LENGTH_SHORT).show()
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reset SQLite to Defaults", fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

/* =========================================================================
 * 12. SCREEN 3: HOSPITAL APPOINTMENT SCHEDULING VIEW
 * ========================================================================= */

@Composable
fun SingleAppointmentsView(
    vm: SingleCareBridgeViewModel,
    snackbarHostState: SnackbarHostState
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var showScheduleForm by remember { mutableStateOf(false) }
    var selectedFilter by remember { mutableStateOf(SingleAppointmentFilter.UPCOMING) }

    // Booking Form State
    val departments = listOf(
        "General Surgery" to Pair("Dr. Sarah Jenkins, MD, FACS", "Metropolitan Surgical Associates - Suite 402"),
        "Wound Care Clinic" to Pair("Dr. Robert Chen, MD", "Advanced Wound Healing Pavilion, Floor 2"),
        "Physical Therapy" to Pair("Dr. Amanda Rivera, PT, DPT", "Rehabilitation & Mobility Center - Room 104"),
        "Clinical Pharmacy" to Pair("Dr. David Miller, PharmD", "Outpatient Surgical Pharmacy - Suite 101"),
        "Telehealth Care" to Pair("Dr. Sarah Jenkins, MD, FACS", "CareBridge Secure Video Consultation")
    )
    var selectedDeptIndex by remember { mutableStateOf(0) }
    val (selectedDoctor, selectedClinic) = departments[selectedDeptIndex].second
    var visitType by remember { mutableStateOf("In-Person Clinic Visit") }
    var selectedDate by remember { mutableStateOf("Oct 28, 2026") }
    var selectedTime by remember { mutableStateOf("10:30 AM") }
    var reasonForVisit by remember { mutableStateOf("Post-operative recovery check and staple inspection") }
    var prepNotes by remember { mutableStateOf("Fast 2 hours prior. Do not apply lotion to incision. Bring current medications.") }
    var requestWheelchair by remember { mutableStateOf(false) }

    // Dialog States
    var appointmentToReschedule by remember { mutableStateOf<SingleFollowUpVisit?>(null) }
    var rescheduleDate by remember { mutableStateOf("Nov 02, 2026") }
    var rescheduleTime by remember { mutableStateOf("11:00 AM") }
    var appointmentToCancel by remember { mutableStateOf<SingleFollowUpVisit?>(null) }
    var appointmentToComplete by remember { mutableStateOf<SingleFollowUpVisit?>(null) }

    val upcomingApts = remember(vm.appointments) { vm.appointments.filter { !it.isCompleted } }
    val pastApts = remember(vm.appointments) { vm.appointments.filter { it.isCompleted } }

    val displayedApts = when (selectedFilter) {
        SingleAppointmentFilter.UPCOMING -> upcomingApts
        SingleAppointmentFilter.PAST -> pastApts
        SingleAppointmentFilter.ALL -> vm.appointments
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Header Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Hospital Appointments",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = CareNavy
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Schedule and manage surgical follow-up visits",
                        fontSize = 13.sp,
                        color = Color(0xFF475569)
                    )
                }
                Button(
                    onClick = { showScheduleForm = !showScheduleForm },
                    colors = ButtonDefaults.buttonColors(containerColor = CareTealBrand),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = if (showScheduleForm) Icons.Default.Close else Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = Color.White
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (showScheduleForm) "Close" else "+ Book",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }

        // 2. Direct Hospital Scheduling Helpline Banner
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0xFFCCFBF1))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(CareTealLight),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocalHospital,
                            contentDescription = null,
                            tint = CareTealBrand,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Metropolitan Surgical Scheduling",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = CareNavy
                        )
                        Text(
                            text = "24/7 post-discharge booking & hotline",
                            fontSize = 12.sp,
                            color = Color(0xFF64748B)
                        )
                    }
                    Button(
                        onClick = { appDial(context, vm.patient.surgicalClinicPhone) },
                        colors = ButtonDefaults.buttonColors(containerColor = CareNavy),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Phone,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Call", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }

        // 3. Interactive Schedule New Appointment Form (Collapsible)
        if (showScheduleForm) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.5.dp, CareTealBrand)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Schedule Hospital Visit",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = CareNavy
                            )
                            IconButton(
                                onClick = { showScheduleForm = false },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Cancel",
                                    tint = Color(0xFF94A3B8)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Department Selector
                        Text(
                            text = "1. Select Clinical Department",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF334155)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(departments.size) { idx ->
                                val (deptName, _) = departments[idx]
                                val isSel = selectedDeptIndex == idx
                                FilterChip(
                                    selected = isSel,
                                    onClick = {
                                        selectedDeptIndex = idx
                                        if (deptName == "Telehealth Care") {
                                            visitType = "Telehealth Video Consultation"
                                        } else {
                                            visitType = "In-Person Clinic Visit"
                                        }
                                    },
                                    label = { Text(deptName, fontSize = 12.sp, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CareTealLight,
                                        selectedLabelColor = CareTealDark
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Doctor & Clinic display
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFE0F2FE)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = Color(0xFF0369A1),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(selectedDoctor, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = CareNavy)
                                    Text(selectedClinic, fontSize = 11.sp, color = Color(0xFF64748B))
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Visit Modality
                        Text(
                            text = "2. Visit Modality",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF334155)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("In-Person Clinic Visit", "Telehealth Video Consultation").forEach { mod ->
                                val isSel = visitType == mod
                                OutlinedButton(
                                    onClick = { visitType = mod },
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, if (isSel) CareTealBrand else Color(0xFFCBD5E1)),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (isSel) CareTealLight else Color.Transparent
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (mod.contains("Video")) Icons.Default.Videocam else Icons.Default.LocalHospital,
                                        contentDescription = null,
                                        tint = if (isSel) CareTealBrand else Color(0xFF64748B),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (mod.contains("Video")) "Video Call" else "In-Person",
                                        fontSize = 12.sp,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSel) CareTealDark else Color(0xFF475569)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Preferred Date
                        Text(
                            text = "3. Preferred Date",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF334155)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val quickDates = listOf("Tomorrow (Oct 25)", "Oct 28, 2026", "Oct 30, 2026", "Nov 02, 2026")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(quickDates) { d ->
                                val actualDate = if (d.contains("(")) "Oct 25, 2026" else d
                                val isSel = selectedDate == actualDate
                                FilterChip(
                                    selected = isSel,
                                    onClick = { selectedDate = actualDate },
                                    label = { Text(d, fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CareTealLight,
                                        selectedLabelColor = CareTealDark
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Time Slot
                        Text(
                            text = "4. Available Time Slot",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF334155)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val timeSlots = listOf("09:00 AM", "10:30 AM", "11:15 AM", "01:30 PM", "02:45 PM", "04:00 PM")
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            timeSlots.take(3).forEach { t ->
                                val isSel = selectedTime == t
                                FilterChip(
                                    selected = isSel,
                                    onClick = { selectedTime = t },
                                    label = { Text(t, fontSize = 11.sp) },
                                    modifier = Modifier.weight(1f),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CareTealBrand,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            timeSlots.drop(3).forEach { t ->
                                val isSel = selectedTime == t
                                FilterChip(
                                    selected = isSel,
                                    onClick = { selectedTime = t },
                                    label = { Text(t, fontSize = 11.sp) },
                                    modifier = Modifier.weight(1f),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CareTealBrand,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Reason / Clinical Focus
                        Text(
                            text = "5. Reason for Visit & Symptoms",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF334155)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val symptomPresets = listOf("Staple Removal", "Incision Site Check", "Pain Management", "Diet Check")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(symptomPresets) { s ->
                                FilterChip(
                                    selected = reasonForVisit.contains(s, ignoreCase = true),
                                    onClick = { reasonForVisit = "$s - routine surgical assessment" },
                                    label = { Text(s, fontSize = 11.sp) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = reasonForVisit,
                            onValueChange = { reasonForVisit = it },
                            placeholder = { Text("Describe specific reason or questions...", fontSize = 13.sp) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp)
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Special Assistance Toggle
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFFF1F5F9))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    imageVector = Icons.Default.Accessible,
                                    contentDescription = null,
                                    tint = CareTealBrand,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text("Wheelchair Assistance", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = CareNavy)
                                    Text("Hospital team greets with wheelchair at entrance", fontSize = 11.sp, color = Color(0xFF64748B))
                                }
                            }
                            Switch(
                                checked = requestWheelchair,
                                onCheckedChange = { requestWheelchair = it },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = CareTealBrand)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Submit Button
                        Button(
                            onClick = {
                                val deptName = departments[selectedDeptIndex].first
                                val location = if (visitType.contains("Video")) {
                                    "Secure Video Room - carebridge.health/visit/${(1000..9999).random()}"
                                } else {
                                    "450 Medical Center Blvd, Pavilion B, Floor 4"
                                }
                                vm.scheduleAppointment(
                                    doctorName = selectedDoctor,
                                    clinicName = selectedClinic,
                                    department = deptName,
                                    visitType = visitType,
                                    date = selectedDate,
                                    time = selectedTime,
                                    location = location,
                                    notes = prepNotes,
                                    symptomsOrReason = reasonForVisit,
                                    transportAssistance = requestWheelchair
                                )
                                showScheduleForm = false
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Appointment confirmed with $selectedDoctor for $selectedDate at $selectedTime")
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CareTealBrand),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Confirm & Schedule Appointment",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        // 4. Tab / Filter Bar: Upcoming vs Past
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedFilter == SingleAppointmentFilter.UPCOMING,
                        onClick = { selectedFilter = SingleAppointmentFilter.UPCOMING },
                        label = { Text("Upcoming (${upcomingApts.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CareTealLight,
                            selectedLabelColor = CareTealDark
                        )
                    )
                    FilterChip(
                        selected = selectedFilter == SingleAppointmentFilter.PAST,
                        onClick = { selectedFilter = SingleAppointmentFilter.PAST },
                        label = { Text("Past Visits (${pastApts.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CareTealLight,
                            selectedLabelColor = CareTealDark
                        )
                    )
                    FilterChip(
                        selected = selectedFilter == SingleAppointmentFilter.ALL,
                        onClick = { selectedFilter = SingleAppointmentFilter.ALL },
                        label = { Text("All (${vm.appointments.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                    )
                }
            }
        }

        // 5. Empty State
        if (displayedApts.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, CareBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(CareSlate50),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = null,
                                tint = Color(0xFF94A3B8),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (selectedFilter == SingleAppointmentFilter.UPCOMING) {
                                "No upcoming appointments scheduled"
                            } else {
                                "No past appointments recorded"
                            },
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = CareNavy
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Post-surgical follow-ups within 14 days of discharge are vital to ensure your incision heals safely without infection.",
                            fontSize = 13.sp,
                            color = Color(0xFF64748B),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = { showScheduleForm = true },
                            colors = ButtonDefaults.buttonColors(containerColor = CareTealBrand),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Schedule an Appointment", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            // 6. Appointments Cards
            items(displayedApts, key = { it.id }) { apt ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, if (!apt.isCompleted) CareBorder else Color(0xFFE2E8F0))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        // Card Header Row: Department Pill, Modality & Status/Countdown
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(CareTealLight)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = apt.department,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = CareTealDark
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFFF1F5F9))
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = if (apt.visitType.contains("Video")) "📹 Telehealth" else "🏥 In-Person",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFF475569)
                                    )
                                }
                            }

                            // Status / Days countdown
                            if (apt.isCompleted) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(CareGreenBg)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text("Completed", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF065F46))
                                }
                            } else {
                                val countdownText = when (apt.daysUntil) {
                                    0 -> "Today"
                                    1 -> "Tomorrow"
                                    else -> "In ${apt.daysUntil} Days"
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFFFEF3C7))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(countdownText, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF92400E))
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Clinician Name
                        Text(
                            text = apt.doctorName,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = CareNavy
                        )
                        Text(
                            text = apt.clinicName,
                            fontSize = 13.sp,
                            color = Color(0xFF64748B)
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Date & Time Callout Box
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFFF8FAFC))
                                .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = null,
                                tint = CareTealBrand,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${apt.date} at ${apt.time}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = CareNavy
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Text(
                                text = apt.status,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (apt.status == "Confirmed") Color(0xFF059669) else CareTealDark
                            )
                        }

                        // Reason for Visit
                        if (apt.symptomsOrReason.isNotBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Focus: ${apt.symptomsOrReason}",
                                fontSize = 12.sp,
                                color = Color(0xFF334155),
                                fontWeight = FontWeight.Medium
                            )
                        }

                        // Location Address
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = Color(0xFF94A3B8),
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = apt.location,
                                fontSize = 12.sp,
                                color = Color(0xFF64748B)
                            )
                        }

                        // Preparation Guidelines
                        if (apt.preparationNotes.isNotBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F5F9)),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Info,
                                        contentDescription = null,
                                        tint = Color(0xFF475569),
                                        modifier = Modifier.size(15.dp).padding(top = 1.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = apt.preparationNotes,
                                        fontSize = 12.sp,
                                        color = Color(0xFF334155)
                                    )
                                }
                            }
                        }

                        // Wheelchair Request Badge
                        if (apt.transportAssistance) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFFEFF6FF))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Accessible,
                                    contentDescription = null,
                                    tint = Color(0xFF2563EB),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Wheelchair assistance requested at entrance",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFF1D4ED8)
                                )
                            }
                        }

                        // Action Buttons on Card
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { appDial(context, apt.contactPhone) },
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(imageVector = Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(14.dp), tint = CareTealBrand)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Call", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = CareNavy)
                            }

                            if (!apt.visitType.contains("Video")) {
                                OutlinedButton(
                                    onClick = {
                                        try {
                                            val gmmIntentUri = Uri.parse("geo:0,0?q=" + Uri.encode(apt.location))
                                            val mapIntent = Intent(Intent.ACTION_VIEW, gmmIntentUri)
                                            context.startActivity(mapIntent)
                                        } catch (_: Exception) {
                                            Toast.makeText(context, apt.location, Toast.LENGTH_LONG).show()
                                        }
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(imageVector = Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(14.dp), tint = CareTealBrand)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Map", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = CareNavy)
                                }
                            }

                            if (!apt.isCompleted) {
                                OutlinedButton(
                                    onClick = {
                                        appointmentToReschedule = apt
                                        rescheduleDate = apt.date
                                        rescheduleTime = apt.time
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Reschedule", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = CareTealDark)
                                }

                                IconButton(
                                    onClick = { appointmentToCancel = apt },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Cancel Appointment",
                                        tint = Color(0xFF94A3B8),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Modal: Reschedule Appointment Dialog
    appointmentToReschedule?.let { apt ->
        AlertDialog(
            onDismissRequest = { appointmentToReschedule = null },
            title = {
                Text("Reschedule Appointment", fontWeight = FontWeight.Bold, color = CareNavy)
            },
            text = {
                Column {
                    Text(
                        text = "Rescheduling visit with ${apt.doctorName} (${apt.department})",
                        fontSize = 13.sp,
                        color = Color(0xFF64748B)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Select New Date:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
                    Spacer(modifier = Modifier.height(6.dp))
                    listOf("Oct 28, 2026", "Oct 30, 2026", "Nov 02, 2026", "Nov 05, 2026").forEach { d ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { rescheduleDate = d }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = rescheduleDate == d,
                                onClick = { rescheduleDate = d }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(d, fontSize = 13.sp, fontWeight = if (rescheduleDate == d) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Select New Time Slot:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("09:00 AM", "11:00 AM", "02:30 PM").forEach { t ->
                            FilterChip(
                                selected = rescheduleTime == t,
                                onClick = { rescheduleTime = t },
                                label = { Text(t, fontSize = 11.sp) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.rescheduleAppointment(apt.id, rescheduleDate, rescheduleTime)
                        appointmentToReschedule = null
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("Appointment rescheduled for $rescheduleDate at $rescheduleTime")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CareTealBrand)
                ) {
                    Text("Save Reschedule", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { appointmentToReschedule = null }) {
                    Text("Cancel", color = Color(0xFF64748B))
                }
            }
        )
    }

    // Modal: Cancel Appointment Confirmation Dialog
    appointmentToCancel?.let { apt ->
        AlertDialog(
            onDismissRequest = { appointmentToCancel = null },
            title = {
                Text("Cancel Appointment?", fontWeight = FontWeight.Bold, color = CareNavy)
            },
            text = {
                Text(
                    text = "Are you sure you want to cancel your visit with ${apt.doctorName} on ${apt.date}? Your surgical team recommends attending routine checks to monitor wound healing.",
                    fontSize = 14.sp,
                    color = Color(0xFF475569)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.cancelAppointment(apt.id)
                        appointmentToCancel = null
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("Appointment cancelled.")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CareRed)
                ) {
                    Text("Yes, Cancel Visit", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { appointmentToCancel = null }) {
                    Text("Keep Appointment", color = Color(0xFF64748B), fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

/* =========================================================================
 * 13. SCREEN 4: SYMPTOM TRIAGE
 * ========================================================================= */

@Composable
fun SingleTriageView(vm: SingleCareBridgeViewModel) {
    val context = LocalContext.current
    var selCat by remember { mutableStateOf<SingleTriageCategory?>(null) }
    var selOpt by remember { mutableStateOf<SingleTriageAnswerOption?>(null) }
    var result by remember { mutableStateOf<SingleTriageLogEntry?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Triage", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = CareNavy)
                if (selCat != null || result != null) {
                    TextButton(onClick = { selCat = null; selOpt = null; result = null }) {
                        Text("Reset", color = CareTealBrand, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Safety Disclaimer Banner
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F5F9)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.Info, contentDescription = null, tint = Color(0xFF475569), modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Not medical advice. In an emergency, call your local emergency number (911) or your hospital hotline immediately.",
                        fontSize = 12.sp,
                        color = Color(0xFF334155),
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
        }

        if (selCat == null && result == null) {
            item {
                Text("Select Symptom Area to Assess:", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = CareNavy)
            }
            items(SingleCareBridgeMockData.triageCategories) { cat ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { selCat = cat; selOpt = null },
                    colors = CardDefaults.cardColors(containerColor = CareWhite),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CareBorder)
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(36.dp).clip(CircleShape).background(CareTealBg), contentAlignment = Alignment.Center) {
                            Icon(imageVector = Icons.Default.HealthAndSafety, contentDescription = null, tint = CareTealBrand, modifier = Modifier.size(20.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cat.title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = CareNavy)
                            Text(cat.subtitle, fontSize = 12.sp, color = Color.Gray)
                        }
                        Icon(imageVector = Icons.Default.ChevronRight, contentDescription = null, tint = Color.Gray)
                    }
                }
            }
        } else if (selCat != null && result == null) {
            val q = selCat!!.questions.first()
            item {
                Text(q.question, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = CareNavy)
            }
            items(q.options) { opt ->
                val isSel = selOpt == opt
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { selOpt = opt },
                    colors = CardDefaults.cardColors(containerColor = if (isSel) CareWhite else CareSlate50),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (isSel) CareTealBrand else CareBorder)
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = isSel, onClick = { selOpt = opt })
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(opt.text, fontSize = 14.sp, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal, color = CareNavy)
                            if (isSel) {
                                Text("Tier: ${opt.resultingTier.label}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = when (opt.resultingTier) {
                                    SingleTriageTier.TIER_3_URGENT -> CareRed
                                    SingleTriageTier.TIER_2_MONITOR -> CareAmber
                                    SingleTriageTier.TIER_1_NORMAL -> CareGreen
                                })
                            }
                        }
                    }
                }
            }
            item {
                Button(
                    onClick = {
                        if (selOpt != null) {
                            result = vm.submitTriage(selCat!!.title, selOpt!!, context)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CareTealBrand),
                    shape = RoundedCornerShape(10.dp),
                    enabled = selOpt != null
                ) {
                    Text("Evaluate Symptoms", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        } else if (result != null) {
            val r = result!!
            val isTier3 = r.tier == SingleTriageTier.TIER_3_URGENT
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = if (isTier3) CareRedBg else CareWhite),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, if (isTier3) CareRed else CareBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(r.tier.label, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = if (isTier3) CareRed else CareNavy)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(r.clinicalGuidance, fontSize = 14.sp, color = Color(0xFF334155))
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Action Taken: ${r.actionTaken}", fontSize = 12.sp, color = Color(0xFF64748B))

                        if (isTier3) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = { appDial(context, vm.getEmergencyPhone()) },
                                colors = ButtonDefaults.buttonColors(containerColor = CareRed),
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(imageVector = Icons.Default.PhoneInTalk, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Call Hospital Hotline", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

/* =========================================================================
 * 14. SCREEN 5: CARE TEAM
 * ========================================================================= */

fun groupDoseLogs(logs: List<DoseLogEntry>): Map<String, List<DoseLogEntry>> {
    val groups = linkedMapOf<String, MutableList<DoseLogEntry>>()
    for (log in logs) {
        val parts = log.timestamp.split(",")
        val dayLabel = when {
            parts[0].trim().equals("Today", ignoreCase = true) -> "TODAY"
            parts[0].trim().equals("Yesterday", ignoreCase = true) -> "YESTERDAY"
            else -> parts[0].trim().uppercase()
        }
        groups.getOrPut(dayLabel) { mutableListOf() }.add(log)
    }
    return groups
}

fun extractDoseTime(timestamp: String): String {
    val parts = timestamp.split(",")
    return if (parts.size > 1) parts.drop(1).joinToString(",").trim() else timestamp
}

@Composable
fun CareTeamContactCard(
    contact: CareBridgeContact,
    onEdit: () -> Unit,
    onCall: () -> Unit
) {
    val initials = remember(contact.name) {
        val cleanName = contact.name.replace("Dr.", "").trim()
        val parts = cleanName.split(" ").filter { it.isNotBlank() }
        if (parts.size >= 2) {
            "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
        } else if (parts.isNotEmpty()) {
            parts[0].take(2).uppercase()
        } else "CT"
    }

    val (avatarBg, avatarText) = remember(initials) {
        when (initials) {
            "MV" -> Color(0xFFCCFBF1) to Color(0xFF0F766E)
            "DV" -> Color(0xFFEDE9FE) to Color(0xFF6D28D9)
            "MS" -> Color(0xFFFEE2E2) to Color(0xFFB91C1C)
            "SJ" -> Color(0xFFFEF3C7) to Color(0xFFB45309)
            else -> {
                val palettes = listOf(
                    Color(0xFFCCFBF1) to Color(0xFF0F766E),
                    Color(0xFFEDE9FE) to Color(0xFF6D28D9),
                    Color(0xFFFEF3C7) to Color(0xFFB45309),
                    Color(0xFFE0F2FE) to Color(0xFF0284C7),
                    Color(0xFFFCE7F3) to Color(0xFFBE185D)
                )
                palettes[kotlin.math.abs(contact.name.hashCode()) % palettes.size]
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 44dp Avatar
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(avatarBg, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initials,
                    color = avatarText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            // Contact Info
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = contact.name,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF0F172A)
                    )
                    if (contact.isPrimary && contact.type == "CAREGIVER") {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .background(Color(0xFFE0F2FE), RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "Primary",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0284C7)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = contact.relationshipOrRole,
                    fontSize = 13.sp,
                    color = Color(0xFF475569)
                )
                Text(
                    text = contact.phone,
                    fontSize = 13.sp,
                    color = Color(0xFF475569)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Edit button (44dp circular, #F1F5F9)
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFF1F5F9))
                    .clickable(onClick = onEdit),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Edit",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF334155)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Call button (44dp circular, teal #0F766E or red #B91C1C for emergency)
            val callBg = if (contact.isEmergency && contact.type == "HOSPITAL") Color(0xFFB91C1C) else Color(0xFF0F766E)
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(callBg)
                    .clickable(onClick = onCall),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Call,
                    contentDescription = "Call ${contact.name}",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactEditBottomSheet(
    contactToEdit: CareBridgeContact?,
    defaultType: String,
    onDismiss: () -> Unit,
    onSave: (CareBridgeContact) -> Unit,
    onDelete: (String) -> Unit
) {
    val isEditMode = contactToEdit != null
    var name by remember { mutableStateOf(contactToEdit?.name ?: "") }
    var relationshipOrRole by remember { mutableStateOf(contactToEdit?.relationshipOrRole ?: "") }
    var phone by remember { mutableStateOf(contactToEdit?.phone ?: "") }
    val type = contactToEdit?.type ?: defaultType
    var isPrimary by remember { mutableStateOf(contactToEdit?.isPrimary ?: false) }
    var isEmergency by remember { mutableStateOf(contactToEdit?.isEmergency ?: false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var nameError by remember { mutableStateOf(false) }
    var phoneError by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
                .navigationBarsPadding()
                .imePadding()
        ) {
            Text(
                text = if (isEditMode) "Edit Contact" else if (type == "CAREGIVER") "Add Caregiver" else "Add Hospital Contact",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF0F172A)
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Name
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    if (it.isNotBlank()) nameError = false
                },
                label = { Text("Name") },
                placeholder = { Text(if (type == "CAREGIVER") "e.g. Marcus Vance" else "e.g. Dr. Sarah Jenkins") },
                isError = nameError,
                supportingText = if (nameError) { { Text("Name is required", color = Color(0xFFDC2626)) } } else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFF0F766E),
                    focusedLabelColor = Color(0xFF0F766E)
                )
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Relationship / Role
            OutlinedTextField(
                value = relationshipOrRole,
                onValueChange = { relationshipOrRole = it },
                label = { Text(if (type == "CAREGIVER") "Relationship" else "Role / Specialty") },
                placeholder = { Text(if (type == "CAREGIVER") "e.g. Spouse, Son" else "e.g. Surgeon · Clinic") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFF0F766E),
                    focusedLabelColor = Color(0xFF0F766E)
                )
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Phone
            OutlinedTextField(
                value = phone,
                onValueChange = {
                    phone = it
                    if (it.isNotBlank()) phoneError = false
                },
                label = { Text("Phone Number") },
                placeholder = { Text("(555) 000-0000") },
                isError = phoneError,
                supportingText = if (phoneError) { { Text("Phone number is required", color = Color(0xFFDC2626)) } } else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFF0F766E),
                    focusedLabelColor = Color(0xFF0F766E)
                )
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Switch options
            if (type == "CAREGIVER") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Primary contact", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Color(0xFF0F172A))
                        Text("First responder for alerts and notifications", fontSize = 12.sp, color = Color(0xFF64748B))
                    }
                    Switch(
                        checked = isPrimary,
                        onCheckedChange = { isPrimary = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = Color(0xFF0F766E)
                        )
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Emergency number", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Color(0xFF0F172A))
                        Text("Shows urgent call button and fast dialer", fontSize = 12.sp, color = Color(0xFF64748B))
                    }
                    Switch(
                        checked = isEmergency,
                        onCheckedChange = { isEmergency = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = Color(0xFFB91C1C)
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Save button (teal, 52dp)
            Button(
                onClick = {
                    val n = name.trim()
                    val p = phone.trim()
                    var valid = true
                    if (n.isBlank()) { nameError = true; valid = false }
                    if (p.isBlank()) { phoneError = true; valid = false }
                    if (valid) {
                        val contact = CareBridgeContact(
                            id = contactToEdit?.id ?: java.util.UUID.randomUUID().toString().take(8),
                            name = n,
                            relationshipOrRole = relationshipOrRole.trim().ifBlank { if (type == "CAREGIVER") "Caregiver" else "Hospital Contact" },
                            phone = p,
                            type = type,
                            isPrimary = if (type == "CAREGIVER") isPrimary else false,
                            isEmergency = if (type == "HOSPITAL") isEmergency else false,
                            sortOrder = contactToEdit?.sortOrder ?: (if (isPrimary) 0 else 1)
                        )
                        onSave(contact)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E))
            ) {
                Text("Save", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }

            // Delete contact in edit mode
            if (isEditMode && contactToEdit != null) {
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Delete contact",
                        color = Color(0xFFDC2626),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    if (showDeleteConfirm && contactToEdit != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = {
                Text("Delete Contact", fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
            },
            text = {
                Text("Are you sure you want to delete ${contactToEdit.name}? This cannot be undone.", color = Color(0xFF475569))
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(contactToEdit.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HospitalReportBottomSheet(
    vm: SingleCareBridgeViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val fhirText = remember {
        CareBridgeFhirSync.buildFhirR4Bundle(
            patient = vm.patient,
            medications = vm.medications,
            triageLogs = vm.triageLogs
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false),
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Hospital Recovery Report",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = "HL7 FHIR R4 standard JSON format",
                        fontSize = 12.sp,
                        color = Color(0xFF64748B)
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp),
                color = Color(0xFF0F172A),
                shape = RoundedCornerShape(12.dp)
            ) {
                LazyColumn(modifier = Modifier.padding(12.dp)) {
                    item {
                        Text(
                            text = fhirText,
                            color = Color(0xFF38BDF8),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        val clip = ClipData.newPlainText("FHIR Bundle JSON", fhirText)
                        (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(clip)
                        Toast.makeText(context, "Copied report JSON to Clipboard", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E))
                ) {
                    Icon(imageVector = Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Copy", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Done")
                }
            }
        }
    }
}

@Composable
private fun CareTeamSectionHeader(
    title: String,
    buttonLabel: String,
    onAddClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF0F172A)
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .border(BorderStroke(1.dp, Color(0xFFCBD5E1)), RoundedCornerShape(50))
                .clickable(onClick = onAddClick)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = buttonLabel,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF0F766E)
            )
        }
    }
}

@Composable
fun SingleCareTeamView(vm: SingleCareBridgeViewModel) {
    val context = LocalContext.current
    var editingContact by remember { mutableStateOf<CareBridgeContact?>(null) }
    var addingContactType by remember { mutableStateOf<String?>(null) }
    var showExportSheet by remember { mutableStateOf(false) }

    val caregivers = remember(vm.contacts) {
        vm.contacts.filter { it.type == "CAREGIVER" }
    }
    val hospitalContacts = remember(vm.contacts) {
        vm.contacts.filter { it.type == "HOSPITAL" }
    }
    val groupedDoses = remember(vm.doseLogs) {
        groupDoseLogs(vm.doseLogs)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF6F8FA))
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Title: Simple 26sp bold "Care Team" on light background (#F6F8FA)
        item {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Care Team",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF0F172A)
            )
        }

        // Section 0: Patients Directory
        item {
            CareTeamSectionHeader(
                title = "Patients",
                buttonLabel = "+ Add Patient",
                onAddClick = { vm.showAddPatientDialog = true }
            )
        }

        items(vm.patients, key = { it.id }) { p ->
            val isActive = p.id == vm.patient.id
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (!isActive) {
                            vm.switchPatient(p.id)
                        }
                    },
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isActive) Color(0xFFF0FDFA) else Color.White
                ),
                border = BorderStroke(
                    1.dp,
                    if (isActive) CareTealBrand else Color(0xFFE2E8F0)
                )
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isActive) CareTealBrand else Color(0xFFE2E8F0),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            val initials = p.name.split(" ")
                                .mapNotNull { it.firstOrNull()?.toString() }
                                .take(2).joinToString("")
                            Text(
                                text = if (initials.isNotEmpty()) initials else "PT",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = if (isActive) Color.White else Color(0xFF475569)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = p.name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = CareNavy
                            )
                            if (isActive) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = Color(0xFFCCFBF1)
                                ) {
                                    Text(
                                        text = "ACTIVE",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF0F766E),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${p.pathway} • Age ${p.age} • ${p.id}",
                            fontSize = 12.sp,
                            color = Color(0xFF64748B)
                        )
                    }
                    if (!isActive) {
                        OutlinedButton(
                            onClick = { vm.switchPatient(p.id) },
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            border = BorderStroke(1.dp, CareBorder)
                        ) {
                            Text("Switch", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = CareNavy)
                        }
                    }
                }
            }
        }

        // Section 1: Caregivers
        item {
            CareTeamSectionHeader(
                title = "Caregivers",
                buttonLabel = "+ Add",
                onAddClick = { addingContactType = "CAREGIVER" }
            )
        }

        items(caregivers, key = { it.id }) { contact ->
            CareTeamContactCard(
                contact = contact,
                onEdit = { editingContact = contact },
                onCall = { appDial(context, contact.phone) }
            )
        }

        // Section 2: Hospital & doctors
        item {
            Spacer(modifier = Modifier.height(4.dp))
            CareTeamSectionHeader(
                title = "Hospital & doctors",
                buttonLabel = "+ Add",
                onAddClick = { addingContactType = "HOSPITAL" }
            )
        }

        items(hospitalContacts, key = { it.id }) { contact ->
            CareTeamContactCard(
                contact = contact,
                onEdit = { editingContact = contact },
                onCall = { appDial(context, contact.phone) }
            )
        }

        // Section 3: Dose history
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Dose history",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A)
                )
                Text(
                    text = "Hospital visits",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF0F766E),
                    modifier = Modifier.clickable {
                        vm.screen = SingleAppScreen.APPOINTMENTS
                    }
                )
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    if (groupedDoses.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No doses taken yet.",
                                fontSize = 14.sp,
                                color = Color(0xFF64748B)
                            )
                        }
                    } else {
                        val groupEntries = groupedDoses.entries.toList()
                        groupEntries.forEachIndexed { groupIndex, (groupName, logs) ->
                            Text(
                                text = groupName,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF475569),
                                letterSpacing = 0.5.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            logs.forEach { log ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // 20dp green check circle
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .background(Color(0xFF0F766E), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = if (log.dosage.isNotBlank() && !log.medName.contains(log.dosage, ignoreCase = true)) {
                                            "${log.medName} ${log.dosage}"
                                        } else {
                                            log.medName
                                        },
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFF0F172A),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = extractDoseTime(log.timestamp),
                                        fontSize = 13.sp,
                                        color = Color(0xFF475569)
                                    )
                                }
                            }
                            if (groupIndex < groupEntries.size - 1) {
                                Spacer(modifier = Modifier.height(10.dp))
                            }
                        }
                    }
                }
            }
        }

        // Bottom link button: Export report for hospital
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Export report for hospital",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF475569),
                    modifier = Modifier.clickable {
                        showExportSheet = true
                    }
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    // Modal Bottom Sheet: Add or Edit Contact
    if (editingContact != null || addingContactType != null) {
        ContactEditBottomSheet(
            contactToEdit = editingContact,
            defaultType = addingContactType ?: "CAREGIVER",
            onDismiss = {
                editingContact = null
                addingContactType = null
            },
            onSave = { updatedContact ->
                vm.saveContact(updatedContact)
                editingContact = null
                addingContactType = null
            },
            onDelete = { contactId ->
                vm.deleteContact(contactId)
                editingContact = null
                addingContactType = null
            }
        )
    }

    // Modal Bottom Sheet: Export Hospital Report
    if (showExportSheet) {
        HospitalReportBottomSheet(
            vm = vm,
            onDismiss = { showExportSheet = false }
        )
    }
}

/* =========================================================================
 * 15. PATIENT REGISTRATION & MULTI-PATIENT SWITCHER DIALOGS
 * ========================================================================= */

@Composable
fun AddPatientDialog(
    vm: SingleCareBridgeViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var ageText by remember { mutableStateOf("45") }
    var pathway by remember { mutableStateOf("Post-Appendectomy Recovery") }
    var surgeryType by remember { mutableStateOf("Laparoscopic Appendectomy") }

    val todayFormatted = remember {
        SimpleDateFormat("MMM dd, yyyy", Locale.US).format(Date())
    }
    var dischargeDate by remember { mutableStateOf(todayFormatted) }
    var dayPostDischargeText by remember { mutableStateOf("1") }
    var hospitalHotline by remember { mutableStateOf(vm.patient.hospitalHotline) }
    var surgicalClinicPhone by remember { mutableStateOf(vm.patient.surgicalClinicPhone) }

    var caregiverName by remember { mutableStateOf("") }
    var caregiverRelationship by remember { mutableStateOf("Spouse") }
    var caregiverPhone by remember { mutableStateOf("") }
    var caregiverEmail by remember { mutableStateOf("") }

    var makeActive by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val presetPathways = listOf(
        "Post-Appendectomy Recovery" to "Laparoscopic Appendectomy",
        "Total Knee Replacement" to "Unilateral Knee Arthroplasty",
        "Cardiac Post-Op Recovery" to "Coronary Artery Bypass Graft (CABG)",
        "Cholecystectomy Recovery" to "Laparoscopic Gallbladder Removal",
        "Hip Arthroplasty Recovery" to "Total Hip Replacement",
        "General Surgical Recovery" to "Elective Laparoscopic Procedure"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f),
            shape = RoundedCornerShape(20.dp),
            color = Color.White
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Add New Patient",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = CareNavy
                        )
                        Text(
                            text = "Register clinical recovery profile",
                            fontSize = 12.sp,
                            color = Color(0xFF64748B)
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close", tint = Color(0xFF64748B))
                    }
                }

                HorizontalDivider(color = Color(0xFFF1F5F9), thickness = 1.dp)

                // Scrollable Form Content
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(vertical = 16.dp)
                ) {
                    // Section 1: Patient Identity
                    item {
                        Text(
                            text = "Patient Information",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = CareNavy
                        )
                    }

                    item {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it; errorMessage = null },
                            label = { Text("Full Patient Name *") },
                            placeholder = { Text("e.g. Robert Chen") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CareTealBrand,
                                unfocusedBorderColor = CareBorder
                            )
                        )
                    }

                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedTextField(
                                value = ageText,
                                onValueChange = { ageText = it },
                                label = { Text("Age") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CareTealBrand,
                                    unfocusedBorderColor = CareBorder
                                )
                            )
                            OutlinedTextField(
                                value = dayPostDischargeText,
                                onValueChange = { dayPostDischargeText = it },
                                label = { Text("Day Post-Discharge") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CareTealBrand,
                                    unfocusedBorderColor = CareBorder
                                )
                            )
                        }
                    }

                    // Section 2: Clinical Pathway & Surgery
                    item {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Recovery Pathway & Surgery",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = CareNavy
                        )
                    }

                    item {
                        Text(
                            text = "Quick Select Pathway:",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF64748B)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(presetPathways) { (path, surg) ->
                                val selected = pathway == path
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = if (selected) CareTealBrand else Color(0xFFF1F5F9),
                                    border = BorderStroke(1.dp, if (selected) CareTealBrand else CareBorder),
                                    modifier = Modifier.clickable {
                                        pathway = path
                                        surgeryType = surg
                                    }
                                ) {
                                    Text(
                                        text = path.split(" ").first() + " " + (path.split(" ").getOrNull(1) ?: ""),
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) Color.White else Color(0xFF334155),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    item {
                        OutlinedTextField(
                            value = pathway,
                            onValueChange = { pathway = it },
                            label = { Text("Clinical Pathway") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CareTealBrand,
                                unfocusedBorderColor = CareBorder
                            )
                        )
                    }

                    item {
                        OutlinedTextField(
                            value = surgeryType,
                            onValueChange = { surgeryType = it },
                            label = { Text("Surgery / Procedure Name") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CareTealBrand,
                                unfocusedBorderColor = CareBorder
                            )
                        )
                    }

                    item {
                        OutlinedTextField(
                            value = dischargeDate,
                            onValueChange = { dischargeDate = it },
                            label = { Text("Discharge Date") },
                            placeholder = { Text("e.g. Oct 24, 2026") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CareTealBrand,
                                unfocusedBorderColor = CareBorder
                            )
                        )
                    }

                    // Section 3: Hospital Hotlines
                    item {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Hospital Contact Numbers",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = CareNavy
                        )
                    }

                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedTextField(
                                value = hospitalHotline,
                                onValueChange = { hospitalHotline = it },
                                label = { Text("24/7 Hotline") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CareTealBrand,
                                    unfocusedBorderColor = CareBorder
                                )
                            )
                            OutlinedTextField(
                                value = surgicalClinicPhone,
                                onValueChange = { surgicalClinicPhone = it },
                                label = { Text("Clinic Phone") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CareTealBrand,
                                    unfocusedBorderColor = CareBorder
                                )
                            )
                        }
                    }

                    // Section 4: Primary Caregiver
                    item {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Primary Caregiver",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = CareNavy
                        )
                    }

                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedTextField(
                                value = caregiverName,
                                onValueChange = { caregiverName = it },
                                label = { Text("Caregiver Name") },
                                placeholder = { Text("e.g. Lisa Chen") },
                                modifier = Modifier.weight(1.2f),
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CareTealBrand,
                                    unfocusedBorderColor = CareBorder
                                )
                            )
                            OutlinedTextField(
                                value = caregiverRelationship,
                                onValueChange = { caregiverRelationship = it },
                                label = { Text("Relationship") },
                                placeholder = { Text("Spouse") },
                                modifier = Modifier.weight(0.8f),
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CareTealBrand,
                                    unfocusedBorderColor = CareBorder
                                )
                            )
                        }
                    }

                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedTextField(
                                value = caregiverPhone,
                                onValueChange = { caregiverPhone = it },
                                label = { Text("Caregiver Phone") },
                                placeholder = { Text("(555) 000-1122") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CareTealBrand,
                                    unfocusedBorderColor = CareBorder
                                )
                            )
                            OutlinedTextField(
                                value = caregiverEmail,
                                onValueChange = { caregiverEmail = it },
                                label = { Text("Caregiver Email") },
                                placeholder = { Text("caregiver@email.com") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CareTealBrand,
                                    unfocusedBorderColor = CareBorder
                                )
                            )
                        }
                    }

                    // Checkbox: Set as active patient
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { makeActive = !makeActive }
                                .padding(vertical = 4.dp)
                        ) {
                            Checkbox(
                                checked = makeActive,
                                onCheckedChange = { makeActive = it },
                                colors = CheckboxDefaults.colors(checkedColor = CareTealBrand)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Set as active patient immediately",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = CareNavy
                            )
                        }
                    }

                    errorMessage?.let { err ->
                        item {
                            Text(
                                text = err,
                                color = CareRed,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                HorizontalDivider(color = Color(0xFFF1F5F9), thickness = 1.dp)

                // Actions Footer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, CareBorder)
                    ) {
                        Text("Cancel", color = Color(0xFF475569))
                    }

                    Button(
                        onClick = {
                            if (name.isBlank()) {
                                errorMessage = "Please enter patient name."
                                return@Button
                            }
                            val newId = "PT-${(10000..99999).random()}"
                            val newProfile = SinglePatientProfile(
                                id = newId,
                                name = name.trim(),
                                age = ageText.toIntOrNull() ?: 40,
                                pathway = pathway.trim().ifEmpty { "General Post-Op Recovery" },
                                surgeryType = surgeryType.trim().ifEmpty { "General Surgery" },
                                dischargeDate = dischargeDate.trim().ifEmpty { todayFormatted },
                                dayPostDischarge = dayPostDischargeText.toIntOrNull() ?: 1,
                                hospitalHotline = hospitalHotline.trim().ifEmpty { "1-800-275-2273" },
                                surgicalClinicPhone = surgicalClinicPhone.trim().ifEmpty { "(555) 439-0199" },
                                caregiver = SingleCaregiverContact(
                                    name = caregiverName.trim().ifEmpty { "Primary Caregiver" },
                                    relationship = caregiverRelationship.trim().ifEmpty { "Family" },
                                    phone = caregiverPhone.trim().ifEmpty { "(555) 000-0000" },
                                    email = caregiverEmail.trim().ifEmpty { "caregiver@carebridge.net" }
                                )
                            )
                            vm.registerPatient(newProfile, makeActive = makeActive)
                            Toast.makeText(context, "Patient ${newProfile.name} registered successfully!", Toast.LENGTH_SHORT).show()
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CareTealBrand),
                        modifier = Modifier.weight(1.5f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Register Patient", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun PatientSwitcherDialog(
    vm: SingleCareBridgeViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var patientToDelete by remember { mutableStateOf<SinglePatientProfile?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.75f),
            shape = RoundedCornerShape(20.dp),
            color = Color.White
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Patients Directory",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = CareNavy
                        )
                        Text(
                            text = "${vm.patients.size} registered patients",
                            fontSize = 12.sp,
                            color = Color(0xFF64748B)
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close", tint = Color(0xFF64748B))
                    }
                }

                HorizontalDivider(color = Color(0xFFF1F5F9), thickness = 1.dp)

                // Patient List
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 14.dp)
                ) {
                    items(vm.patients, key = { it.id }) { p ->
                        val isActive = p.id == vm.patient.id
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (!isActive) {
                                        vm.switchPatient(p.id)
                                        Toast.makeText(context, "Active patient: ${p.name}", Toast.LENGTH_SHORT).show()
                                        onDismiss()
                                    }
                                },
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isActive) Color(0xFFF0FDFA) else Color.White
                            ),
                            border = BorderStroke(
                                1.5.dp,
                                if (isActive) CareTealBrand else Color(0xFFE2E8F0)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (isActive) CareTealBrand else Color(0xFFE2E8F0),
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        val initials = p.name.split(" ")
                                            .mapNotNull { it.firstOrNull()?.toString() }
                                            .take(2).joinToString("")
                                        Text(
                                            text = if (initials.isNotEmpty()) initials else "PT",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = if (isActive) Color.White else Color(0xFF475569)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = p.name,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = CareNavy
                                        )
                                        if (isActive) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = Color(0xFFCCFBF1)
                                            ) {
                                                Text(
                                                    text = "ACTIVE",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFF0F766E),
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${p.pathway} • Age ${p.age}",
                                        fontSize = 12.sp,
                                        color = Color(0xFF64748B)
                                    )
                                    Text(
                                        text = "ID: ${p.id} • ${p.surgeryType}",
                                        fontSize = 11.sp,
                                        color = Color(0xFF94A3B8)
                                    )
                                }

                                if (!isActive && vm.patients.size > 1) {
                                    IconButton(
                                        onClick = { patientToDelete = p },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Delete",
                                            tint = Color(0xFF94A3B8),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = Color(0xFFF1F5F9), thickness = 1.dp)

                // Bottom Register Button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                ) {
                    Button(
                        onClick = {
                            onDismiss()
                            vm.showAddPatientDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CareTealBrand),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add New Patient", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    patientToDelete?.let { p ->
        AlertDialog(
            onDismissRequest = { patientToDelete = null },
            title = {
                Text("Remove Patient Profile?", fontWeight = FontWeight.Bold, color = CareNavy)
            },
            text = {
                Text(
                    "Are you sure you want to remove ${p.name} (${p.id}) from the app?",
                    fontSize = 14.sp,
                    color = Color(0xFF475569)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.deletePatient(p.id)
                        patientToDelete = null
                        Toast.makeText(context, "Removed ${p.name}", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CareRed)
                ) {
                    Text("Remove", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { patientToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
