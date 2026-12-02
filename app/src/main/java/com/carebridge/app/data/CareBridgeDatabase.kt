package com.carebridge.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.carebridge.app.*

/**
 * CareBridge SQLite Database Helper
 * Provides complete local persistence across app restarts and device reboots for:
 * 1. Active medications and dose adherence status
 * 2. Dose action history audit logs
 * 3. Clinical triage assessments and escalation states
 * 4. Caregivers & Hospital care team contacts
 * 5. Hospital EHR / FHIR cloud sync logs
 */
class CareBridgeDatabase(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        const val DATABASE_NAME = "carebridge_recovery.db"
        const val DATABASE_VERSION = 5

        // Table Names
        const val TABLE_MEDICATIONS = "medications"
        const val TABLE_DOSE_LOGS = "dose_logs"
        const val TABLE_TRIAGE_LOGS = "triage_logs"
        const val TABLE_SYNC_EVENTS = "sync_events"
        const val TABLE_CONTACTS = "contacts"
        const val TABLE_APPOINTMENTS = "appointments"
        const val TABLE_PATIENTS = "patients"

        @Volatile
        private var instance: CareBridgeDatabase? = null

        fun getInstance(context: Context): CareBridgeDatabase {
            return instance ?: synchronized(this) {
                instance ?: CareBridgeDatabase(context.applicationContext).also { instance = it }
            }
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        // Table 1: Medications
        db.execSQL("""
            CREATE TABLE $TABLE_MEDICATIONS (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                dosage TEXT NOT NULL,
                frequency TEXT NOT NULL,
                scheduled_times TEXT NOT NULL,
                instructions TEXT NOT NULL,
                status TEXT NOT NULL,
                last_taken_timestamp TEXT,
                purpose TEXT NOT NULL,
                is_as_needed INTEGER NOT NULL DEFAULT 0,
                max_daily_dose_mg INTEGER NOT NULL DEFAULT 0,
                dose_unit_mg INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())

        // Table 2: Dose Logs
        db.execSQL("""
            CREATE TABLE $TABLE_DOSE_LOGS (
                id TEXT PRIMARY KEY,
                med_id TEXT NOT NULL,
                med_name TEXT NOT NULL,
                dosage TEXT NOT NULL,
                action TEXT NOT NULL,
                timestamp TEXT NOT NULL
            )
        """.trimIndent())

        // Table 3: Triage Logs
        db.execSQL("""
            CREATE TABLE $TABLE_TRIAGE_LOGS (
                id TEXT PRIMARY KEY,
                timestamp TEXT NOT NULL,
                primary_symptom TEXT NOT NULL,
                specific_findings TEXT NOT NULL,
                tier TEXT NOT NULL,
                clinical_guidance TEXT NOT NULL,
                action_taken TEXT NOT NULL,
                escalation_status TEXT NOT NULL,
                caregiver_notified INTEGER NOT NULL,
                resolved_timestamp TEXT
            )
        """.trimIndent())

        // Table 4: Cloud Sync Events
        db.execSQL("""
            CREATE TABLE $TABLE_SYNC_EVENTS (
                id TEXT PRIMARY KEY,
                resource_type TEXT NOT NULL,
                status TEXT NOT NULL,
                timestamp TEXT NOT NULL,
                details TEXT NOT NULL
            )
        """.trimIndent())

        // Table 5: Care Team Contacts
        db.execSQL("""
            CREATE TABLE $TABLE_CONTACTS (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                relationship_or_role TEXT NOT NULL,
                phone TEXT NOT NULL,
                type TEXT NOT NULL,
                is_primary INTEGER NOT NULL DEFAULT 0,
                is_emergency INTEGER NOT NULL DEFAULT 0,
                sort_order INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())

        // Table 6: Hospital Appointments
        db.execSQL("""
            CREATE TABLE $TABLE_APPOINTMENTS (
                id TEXT PRIMARY KEY,
                doctor_name TEXT NOT NULL,
                clinic_name TEXT NOT NULL,
                date TEXT NOT NULL,
                time TEXT NOT NULL,
                location TEXT NOT NULL,
                preparation_notes TEXT NOT NULL,
                days_until INTEGER NOT NULL,
                is_completed INTEGER NOT NULL DEFAULT 0,
                department TEXT NOT NULL,
                visit_type TEXT NOT NULL,
                contact_phone TEXT NOT NULL,
                status TEXT NOT NULL,
                symptoms_or_reason TEXT NOT NULL,
                transport_assistance INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())

        // Table 7: Registered Patients
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS $TABLE_PATIENTS (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                age INTEGER NOT NULL DEFAULT 40,
                pathway TEXT NOT NULL,
                surgery_type TEXT NOT NULL,
                discharge_date TEXT NOT NULL,
                day_post_discharge INTEGER NOT NULL DEFAULT 1,
                hospital_hotline TEXT NOT NULL,
                surgical_clinic_phone TEXT NOT NULL,
                caregiver_name TEXT NOT NULL,
                caregiver_relationship TEXT NOT NULL,
                caregiver_phone TEXT NOT NULL,
                caregiver_email TEXT NOT NULL,
                is_active INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())

        // Seed initial mock data into database
        seedInitialData(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            try {
                db.execSQL("ALTER TABLE $TABLE_MEDICATIONS ADD COLUMN is_as_needed INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE $TABLE_MEDICATIONS ADD COLUMN max_daily_dose_mg INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE $TABLE_MEDICATIONS ADD COLUMN dose_unit_mg INTEGER NOT NULL DEFAULT 0")
            } catch (_: Exception) {}
        }
        if (oldVersion < 3) {
            try {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS $TABLE_CONTACTS (
                        id TEXT PRIMARY KEY,
                        name TEXT NOT NULL,
                        relationship_or_role TEXT NOT NULL,
                        phone TEXT NOT NULL,
                        type TEXT NOT NULL,
                        is_primary INTEGER NOT NULL DEFAULT 0,
                        is_emergency INTEGER NOT NULL DEFAULT 0,
                        sort_order INTEGER NOT NULL DEFAULT 0
                    )
                """.trimIndent())
                seedInitialContacts(db)
            } catch (_: Exception) {}
        }
        if (oldVersion < 4) {
            try {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS $TABLE_APPOINTMENTS (
                        id TEXT PRIMARY KEY,
                        doctor_name TEXT NOT NULL,
                        clinic_name TEXT NOT NULL,
                        date TEXT NOT NULL,
                        time TEXT NOT NULL,
                        location TEXT NOT NULL,
                        preparation_notes TEXT NOT NULL,
                        days_until INTEGER NOT NULL,
                        is_completed INTEGER NOT NULL DEFAULT 0,
                        department TEXT NOT NULL,
                        visit_type TEXT NOT NULL,
                        contact_phone TEXT NOT NULL,
                        status TEXT NOT NULL,
                        symptoms_or_reason TEXT NOT NULL,
                        transport_assistance INTEGER NOT NULL DEFAULT 0
                    )
                """.trimIndent())
                seedInitialAppointments(db)
            } catch (_: Exception) {}
        }
        if (oldVersion < 5) {
            try {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS $TABLE_PATIENTS (
                        id TEXT PRIMARY KEY,
                        name TEXT NOT NULL,
                        age INTEGER NOT NULL DEFAULT 40,
                        pathway TEXT NOT NULL,
                        surgery_type TEXT NOT NULL,
                        discharge_date TEXT NOT NULL,
                        day_post_discharge INTEGER NOT NULL DEFAULT 1,
                        hospital_hotline TEXT NOT NULL,
                        surgical_clinic_phone TEXT NOT NULL,
                        caregiver_name TEXT NOT NULL,
                        caregiver_relationship TEXT NOT NULL,
                        caregiver_phone TEXT NOT NULL,
                        caregiver_email TEXT NOT NULL,
                        is_active INTEGER NOT NULL DEFAULT 0
                    )
                """.trimIndent())
                seedInitialPatients(db)
            } catch (_: Exception) {}
        }
    }

    private fun seedInitialData(db: SQLiteDatabase) {
        SingleCareBridgeMockData.medications.forEach { med ->
            val cv = ContentValues().apply {
                put("id", med.id)
                put("name", med.name)
                put("dosage", med.dosage)
                put("frequency", med.frequency)
                put("scheduled_times", med.scheduledTimes.joinToString("||"))
                put("instructions", med.instructions)
                put("status", med.status.name)
                put("last_taken_timestamp", med.lastTakenTimestamp)
                put("purpose", med.purpose)
                put("is_as_needed", if (med.isAsNeeded) 1 else 0)
                put("max_daily_dose_mg", med.maxDailyDoseMg)
                put("dose_unit_mg", med.doseUnitMg)
            }
            db.insertWithOnConflict(TABLE_MEDICATIONS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        }

        SingleCareBridgeMockData.triageLogs.forEach { log ->
            val cv = ContentValues().apply {
                put("id", log.id)
                put("timestamp", log.timestamp)
                put("primary_symptom", log.primarySymptom)
                put("specific_findings", log.specificFindings.joinToString("||"))
                put("tier", log.tier.name)
                put("clinical_guidance", log.clinicalGuidance)
                put("action_taken", log.actionTaken)
                put("escalation_status", log.escalationStatus.name)
                put("caregiver_notified", if (log.caregiverNotified) 1 else 0)
                put("resolved_timestamp", log.resolvedTimestamp)
            }
            db.insertWithOnConflict(TABLE_TRIAGE_LOGS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        }

        // Seed initial dose logs: matching Care Team screenshot
        val initialDoseLogs = listOf(
            Triple("med-1", "Amoxicillin 500 mg", "500 mg") to "Today, 1:55 PM",
            Triple("med-2", "Paracetamol 650 mg", "650 mg") to "Today, 9:10 AM",
            Triple("med-1", "Amoxicillin 500 mg", "500 mg") to "Today, 8:05 AM",
            Triple("med-1", "Amoxicillin 500 mg", "500 mg") to "Yesterday, 8:02 PM",
            Triple("med-1", "Amoxicillin 500 mg", "500 mg") to "Yesterday, 8:10 AM"
        )
        initialDoseLogs.forEachIndexed { idx, pair ->
            val cv = ContentValues().apply {
                put("id", "dose-seed-$idx")
                put("med_id", pair.first.first)
                put("med_name", pair.first.second)
                put("dosage", pair.first.third)
                put("action", "DOSE_LOGGED")
                put("timestamp", pair.second)
            }
            db.insertWithOnConflict(TABLE_DOSE_LOGS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        }

        seedInitialContacts(db)
        seedInitialAppointments(db)
        seedInitialPatients(db)
    }

    private fun seedInitialPatients(db: SQLiteDatabase) {
        val p = SingleCareBridgeMockData.patient
        val cv = ContentValues().apply {
            put("id", p.id)
            put("name", p.name)
            put("age", p.age)
            put("pathway", p.pathway)
            put("surgery_type", p.surgeryType)
            put("discharge_date", p.dischargeDate)
            put("day_post_discharge", p.dayPostDischarge)
            put("hospital_hotline", p.hospitalHotline)
            put("surgical_clinic_phone", p.surgicalClinicPhone)
            put("caregiver_name", p.caregiver.name)
            put("caregiver_relationship", p.caregiver.relationship)
            put("caregiver_phone", p.caregiver.phone)
            put("caregiver_email", p.caregiver.email)
            put("is_active", 1)
        }
        db.insertWithOnConflict(TABLE_PATIENTS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun seedInitialContacts(db: SQLiteDatabase) {
        val initialContacts = listOf(
            CareBridgeContact(
                id = "cnt-1",
                name = "Marcus Vance",
                relationshipOrRole = "Spouse",
                phone = "(555) 234-5678",
                type = "CAREGIVER",
                isPrimary = true,
                isEmergency = false,
                sortOrder = 1
            ),
            CareBridgeContact(
                id = "cnt-2",
                name = "Daniel Vance",
                relationshipOrRole = "Son",
                phone = "(555) 010-4417",
                type = "CAREGIVER",
                isPrimary = false,
                isEmergency = false,
                sortOrder = 2
            ),
            CareBridgeContact(
                id = "cnt-3",
                name = "Metropolitan Surgical",
                relationshipOrRole = "24/7 surgical hotline",
                phone = "(555) 010-2200",
                type = "HOSPITAL",
                isPrimary = false,
                isEmergency = true,
                sortOrder = 1
            ),
            CareBridgeContact(
                id = "cnt-4",
                name = "Dr. Sarah Jenkins",
                relationshipOrRole = "Surgeon · Clinic",
                phone = "(555) 010-2231",
                type = "HOSPITAL",
                isPrimary = false,
                isEmergency = false,
                sortOrder = 2
            )
        )

        initialContacts.forEach { c ->
            val cv = ContentValues().apply {
                put("id", c.id)
                put("name", c.name)
                put("relationship_or_role", c.relationshipOrRole)
                put("phone", c.phone)
                put("type", c.type)
                put("is_primary", if (c.isPrimary) 1 else 0)
                put("is_emergency", if (c.isEmergency) 1 else 0)
                put("sort_order", c.sortOrder)
            }
            db.insertWithOnConflict(TABLE_CONTACTS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    private fun seedInitialAppointments(db: SQLiteDatabase) {
        SingleCareBridgeMockData.appointments.forEach { apt ->
            val cv = ContentValues().apply {
                put("id", apt.id)
                put("doctor_name", apt.doctorName)
                put("clinic_name", apt.clinicName)
                put("date", apt.date)
                put("time", apt.time)
                put("location", apt.location)
                put("preparation_notes", apt.preparationNotes)
                put("days_until", apt.daysUntil)
                put("is_completed", if (apt.isCompleted) 1 else 0)
                put("department", apt.department)
                put("visit_type", apt.visitType)
                put("contact_phone", apt.contactPhone)
                put("status", apt.status)
                put("symptoms_or_reason", apt.symptomsOrReason)
                put("transport_assistance", if (apt.transportAssistance) 1 else 0)
            }
            db.insertWithOnConflict(TABLE_APPOINTMENTS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    // =========================================================================
    // CRUD OPERATIONS: MEDICATIONS
    // =========================================================================

    fun getAllMedications(): List<SingleMedication> {
        val list = mutableListOf<SingleMedication>()
        val db = readableDatabase
        val cursor = db.query(TABLE_MEDICATIONS, null, null, null, null, null, "name ASC")
        cursor.use { c ->
            val idIdx = c.getColumnIndexOrThrow("id")
            val nameIdx = c.getColumnIndexOrThrow("name")
            val dosageIdx = c.getColumnIndexOrThrow("dosage")
            val freqIdx = c.getColumnIndexOrThrow("frequency")
            val timesIdx = c.getColumnIndexOrThrow("scheduled_times")
            val instrIdx = c.getColumnIndexOrThrow("instructions")
            val statusIdx = c.getColumnIndexOrThrow("status")
            val lastTakenIdx = c.getColumnIndexOrThrow("last_taken_timestamp")
            val purposeIdx = c.getColumnIndexOrThrow("purpose")
            val isAsNeededIdx = c.getColumnIndex("is_as_needed")
            val maxDailyIdx = c.getColumnIndex("max_daily_dose_mg")
            val unitMgIdx = c.getColumnIndex("dose_unit_mg")

            while (c.moveToNext()) {
                val statusStr = c.getString(statusIdx)
                val status = try { SingleMedicationStatus.valueOf(statusStr) } catch (_: Exception) { SingleMedicationStatus.PENDING }
                val times = c.getString(timesIdx).split("||").filter { it.isNotBlank() }
                val isAsNeeded = if (isAsNeededIdx >= 0) c.getInt(isAsNeededIdx) == 1 else false
                val maxDaily = if (maxDailyIdx >= 0) c.getInt(maxDailyIdx) else 0
                val unitMg = if (unitMgIdx >= 0) c.getInt(unitMgIdx) else 0

                list.add(
                    SingleMedication(
                        id = c.getString(idIdx),
                        name = c.getString(nameIdx),
                        dosage = c.getString(dosageIdx),
                        frequency = c.getString(freqIdx),
                        scheduledTimes = times,
                        instructions = c.getString(instrIdx),
                        status = status,
                        lastTakenTimestamp = c.getString(lastTakenIdx),
                        purpose = c.getString(purposeIdx),
                        isAsNeeded = isAsNeeded,
                        maxDailyDoseMg = maxDaily,
                        doseUnitMg = unitMg
                    )
                )
            }
        }
        return list
    }

    fun upsertMedication(med: SingleMedication) {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put("id", med.id)
            put("name", med.name)
            put("dosage", med.dosage)
            put("frequency", med.frequency)
            put("scheduled_times", med.scheduledTimes.joinToString("||"))
            put("instructions", med.instructions)
            put("status", med.status.name)
            put("last_taken_timestamp", med.lastTakenTimestamp)
            put("purpose", med.purpose)
            put("is_as_needed", if (med.isAsNeeded) 1 else 0)
            put("max_daily_dose_mg", med.maxDailyDoseMg)
            put("dose_unit_mg", med.doseUnitMg)
        }
        db.insertWithOnConflict(TABLE_MEDICATIONS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun updateMedicationStatus(id: String, status: SingleMedicationStatus, timestamp: String?) {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put("status", status.name)
            put("last_taken_timestamp", timestamp)
        }
        db.update(TABLE_MEDICATIONS, cv, "id = ?", arrayOf(id))
    }

    fun updateMedicationTimes(id: String, times: List<String>) {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put("scheduled_times", times.joinToString("||"))
        }
        db.update(TABLE_MEDICATIONS, cv, "id = ?", arrayOf(id))
    }

    fun deleteMedication(id: String) {
        val db = writableDatabase
        db.delete(TABLE_MEDICATIONS, "id = ?", arrayOf(id))
    }

    // =========================================================================
    // CRUD OPERATIONS: CARE TEAM CONTACTS
    // =========================================================================

    fun getAllContacts(): List<CareBridgeContact> {
        val list = mutableListOf<CareBridgeContact>()
        val db = writableDatabase
        // Ensure table exists
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS $TABLE_CONTACTS (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                relationship_or_role TEXT NOT NULL,
                phone TEXT NOT NULL,
                type TEXT NOT NULL,
                is_primary INTEGER NOT NULL DEFAULT 0,
                is_emergency INTEGER NOT NULL DEFAULT 0,
                sort_order INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())

        val cursor = db.query(
            TABLE_CONTACTS,
            null,
            null,
            null,
            null,
            null,
            "is_primary DESC, sort_order ASC, name ASC"
        )
        cursor.use { c ->
            val idIdx = c.getColumnIndexOrThrow("id")
            val nameIdx = c.getColumnIndexOrThrow("name")
            val roleIdx = c.getColumnIndexOrThrow("relationship_or_role")
            val phoneIdx = c.getColumnIndexOrThrow("phone")
            val typeIdx = c.getColumnIndexOrThrow("type")
            val primaryIdx = c.getColumnIndexOrThrow("is_primary")
            val emergIdx = c.getColumnIndexOrThrow("is_emergency")
            val sortIdx = c.getColumnIndexOrThrow("sort_order")

            while (c.moveToNext()) {
                list.add(
                    CareBridgeContact(
                        id = c.getString(idIdx),
                        name = c.getString(nameIdx),
                        relationshipOrRole = c.getString(roleIdx),
                        phone = c.getString(phoneIdx),
                        type = c.getString(typeIdx),
                        isPrimary = c.getInt(primaryIdx) == 1,
                        isEmergency = c.getInt(emergIdx) == 1,
                        sortOrder = c.getInt(sortIdx)
                    )
                )
            }
        }

        if (list.isEmpty()) {
            seedInitialContacts(db)
            return getAllContacts()
        }
        return list
    }

    fun upsertContact(contact: CareBridgeContact) {
        val db = writableDatabase
        // If setting as primary caregiver, reset existing primary caregivers
        if (contact.isPrimary && contact.type == "CAREGIVER") {
            val resetCv = ContentValues().apply { put("is_primary", 0) }
            db.update(TABLE_CONTACTS, resetCv, "type = ?", arrayOf("CAREGIVER"))
        }

        val cv = ContentValues().apply {
            put("id", contact.id)
            put("name", contact.name)
            put("relationship_or_role", contact.relationshipOrRole)
            put("phone", contact.phone)
            put("type", contact.type)
            put("is_primary", if (contact.isPrimary) 1 else 0)
            put("is_emergency", if (contact.isEmergency) 1 else 0)
            put("sort_order", contact.sortOrder)
        }
        db.insertWithOnConflict(TABLE_CONTACTS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteContact(id: String) {
        val db = writableDatabase
        db.delete(TABLE_CONTACTS, "id = ?", arrayOf(id))
    }

    // =========================================================================
    // CRUD OPERATIONS: TRIAGE ASSESSMENTS
    // =========================================================================

    fun getAllTriageLogs(): List<SingleTriageLogEntry> {
        val list = mutableListOf<SingleTriageLogEntry>()
        val db = readableDatabase
        val cursor = db.query(TABLE_TRIAGE_LOGS, null, null, null, null, null, "rowid DESC")
        cursor.use { c ->
            val idIdx = c.getColumnIndexOrThrow("id")
            val timeIdx = c.getColumnIndexOrThrow("timestamp")
            val symIdx = c.getColumnIndexOrThrow("primary_symptom")
            val findIdx = c.getColumnIndexOrThrow("specific_findings")
            val tierIdx = c.getColumnIndexOrThrow("tier")
            val guideIdx = c.getColumnIndexOrThrow("clinical_guidance")
            val actIdx = c.getColumnIndexOrThrow("action_taken")
            val escIdx = c.getColumnIndexOrThrow("escalation_status")
            val careIdx = c.getColumnIndexOrThrow("caregiver_notified")
            val resIdx = c.getColumnIndexOrThrow("resolved_timestamp")

            while (c.moveToNext()) {
                val tier = try { SingleTriageTier.valueOf(c.getString(tierIdx)) } catch (_: Exception) { SingleTriageTier.TIER_1_NORMAL }
                val esc = try { SingleEscalationStatus.valueOf(c.getString(escIdx)) } catch (_: Exception) { SingleEscalationStatus.RESOLVED }
                val findings = c.getString(findIdx).split("||").filter { it.isNotBlank() }

                list.add(
                    SingleTriageLogEntry(
                        id = c.getString(idIdx),
                        timestamp = c.getString(timeIdx),
                        primarySymptom = c.getString(symIdx),
                        specificFindings = findings,
                        tier = tier,
                        clinicalGuidance = c.getString(guideIdx),
                        actionTaken = c.getString(actIdx),
                        escalationStatus = esc,
                        caregiverNotified = c.getInt(careIdx) == 1,
                        resolvedTimestamp = c.getString(resIdx)
                    )
                )
            }
        }
        return list
    }

    fun insertTriageLog(entry: SingleTriageLogEntry) {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put("id", entry.id)
            put("timestamp", entry.timestamp)
            put("primary_symptom", entry.primarySymptom)
            put("specific_findings", entry.specificFindings.joinToString("||"))
            put("tier", entry.tier.name)
            put("clinical_guidance", entry.clinicalGuidance)
            put("action_taken", entry.actionTaken)
            put("escalation_status", entry.escalationStatus.name)
            put("caregiver_notified", if (entry.caregiverNotified) 1 else 0)
            put("resolved_timestamp", entry.resolvedTimestamp)
        }
        db.insertWithOnConflict(TABLE_TRIAGE_LOGS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun resolveEscalation(id: String, resolvedTime: String) {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put("escalation_status", SingleEscalationStatus.RESOLVED.name)
            put("resolved_timestamp", resolvedTime)
        }
        db.update(TABLE_TRIAGE_LOGS, cv, "id = ?", arrayOf(id))
    }

    // =========================================================================
    // CRUD OPERATIONS: DOSE ACTION HISTORY AUDIT LOG
    // =========================================================================

    fun insertDoseLog(medId: String, medName: String, dosage: String, action: String, timestamp: String) {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put("id", java.util.UUID.randomUUID().toString().take(8))
            put("med_id", medId)
            put("med_name", medName)
            put("dosage", dosage)
            put("action", action)
            put("timestamp", timestamp)
        }
        db.insert(TABLE_DOSE_LOGS, null, cv)
    }

    fun removeLatestDoseLog(medId: String) {
        val db = writableDatabase
        db.execSQL("""
            DELETE FROM $TABLE_DOSE_LOGS WHERE rowid IN (
                SELECT rowid FROM $TABLE_DOSE_LOGS 
                WHERE med_id = ? AND action = 'DOSE_LOGGED' 
                ORDER BY rowid DESC LIMIT 1
            )
        """, arrayOf(medId))
    }

    fun getTakenDoseLogs(): List<DoseLogEntry> {
        val list = mutableListOf<DoseLogEntry>()
        val db = readableDatabase
        val cursor = db.query(
            TABLE_DOSE_LOGS,
            null,
            "action = ?",
            arrayOf("DOSE_LOGGED"),
            null,
            null,
            "rowid DESC LIMIT 50"
        )
        cursor.use { c ->
            val idIdx = c.getColumnIndexOrThrow("id")
            val medNameIdx = c.getColumnIndexOrThrow("med_name")
            val dosageIdx = c.getColumnIndexOrThrow("dosage")
            val actionIdx = c.getColumnIndexOrThrow("action")
            val timeIdx = c.getColumnIndexOrThrow("timestamp")

            while (c.moveToNext()) {
                list.add(
                    DoseLogEntry(
                        id = c.getString(idIdx),
                        medName = c.getString(medNameIdx),
                        dosage = c.getString(dosageIdx),
                        action = c.getString(actionIdx),
                        timestamp = c.getString(timeIdx)
                    )
                )
            }
        }
        return list
    }

    // =========================================================================
    // CRUD OPERATIONS: HOSPITAL APPOINTMENTS
    // =========================================================================

    fun upsertAppointment(apt: SingleFollowUpVisit) {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put("id", apt.id)
            put("doctor_name", apt.doctorName)
            put("clinic_name", apt.clinicName)
            put("date", apt.date)
            put("time", apt.time)
            put("location", apt.location)
            put("preparation_notes", apt.preparationNotes)
            put("days_until", apt.daysUntil)
            put("is_completed", if (apt.isCompleted) 1 else 0)
            put("department", apt.department)
            put("visit_type", apt.visitType)
            put("contact_phone", apt.contactPhone)
            put("status", apt.status)
            put("symptoms_or_reason", apt.symptomsOrReason)
            put("transport_assistance", if (apt.transportAssistance) 1 else 0)
        }
        db.insertWithOnConflict(TABLE_APPOINTMENTS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteAppointment(id: String) {
        val db = writableDatabase
        db.delete(TABLE_APPOINTMENTS, "id = ?", arrayOf(id))
    }

    fun getAllAppointments(): List<SingleFollowUpVisit> {
        val list = mutableListOf<SingleFollowUpVisit>()
        val db = readableDatabase
        val cursor = db.query(TABLE_APPOINTMENTS, null, null, null, null, null, "rowid ASC")
        cursor.use { c ->
            val idIdx = c.getColumnIndexOrThrow("id")
            val docIdx = c.getColumnIndexOrThrow("doctor_name")
            val clinicIdx = c.getColumnIndexOrThrow("clinic_name")
            val dateIdx = c.getColumnIndexOrThrow("date")
            val timeIdx = c.getColumnIndexOrThrow("time")
            val locIdx = c.getColumnIndexOrThrow("location")
            val prepIdx = c.getColumnIndexOrThrow("preparation_notes")
            val daysIdx = c.getColumnIndexOrThrow("days_until")
            val compIdx = c.getColumnIndexOrThrow("is_completed")
            val deptIdx = c.getColumnIndexOrThrow("department")
            val visitIdx = c.getColumnIndexOrThrow("visit_type")
            val phoneIdx = c.getColumnIndexOrThrow("contact_phone")
            val statusIdx = c.getColumnIndexOrThrow("status")
            val reasonIdx = c.getColumnIndexOrThrow("symptoms_or_reason")
            val transIdx = c.getColumnIndexOrThrow("transport_assistance")

            while (c.moveToNext()) {
                list.add(
                    SingleFollowUpVisit(
                        id = c.getString(idIdx),
                        doctorName = c.getString(docIdx),
                        clinicName = c.getString(clinicIdx),
                        date = c.getString(dateIdx),
                        time = c.getString(timeIdx),
                        location = c.getString(locIdx),
                        preparationNotes = c.getString(prepIdx),
                        daysUntil = c.getInt(daysIdx),
                        isCompleted = c.getInt(compIdx) == 1,
                        department = c.getString(deptIdx),
                        visitType = c.getString(visitIdx),
                        contactPhone = c.getString(phoneIdx),
                        status = c.getString(statusIdx),
                        symptomsOrReason = c.getString(reasonIdx),
                        transportAssistance = c.getInt(transIdx) == 1
                    )
                )
            }
        }
        return list
    }

    // =========================================================================
    // CRUD OPERATIONS: PATIENTS
    // =========================================================================

    fun getAllPatients(): List<SinglePatientProfile> {
        val list = mutableListOf<SinglePatientProfile>()
        val db = readableDatabase
        val cursor = db.rawQuery("SELECT * FROM $TABLE_PATIENTS ORDER BY rowid ASC", null)
        cursor.use { c ->
            val idIdx = c.getColumnIndexOrThrow("id")
            val nameIdx = c.getColumnIndexOrThrow("name")
            val ageIdx = c.getColumnIndexOrThrow("age")
            val pathwayIdx = c.getColumnIndexOrThrow("pathway")
            val surgeryIdx = c.getColumnIndexOrThrow("surgery_type")
            val dischargeIdx = c.getColumnIndexOrThrow("discharge_date")
            val dayIdx = c.getColumnIndexOrThrow("day_post_discharge")
            val hotlineIdx = c.getColumnIndexOrThrow("hospital_hotline")
            val clinicIdx = c.getColumnIndexOrThrow("surgical_clinic_phone")
            val cNameIdx = c.getColumnIndexOrThrow("caregiver_name")
            val cRelIdx = c.getColumnIndexOrThrow("caregiver_relationship")
            val cPhoneIdx = c.getColumnIndexOrThrow("caregiver_phone")
            val cEmailIdx = c.getColumnIndexOrThrow("caregiver_email")

            while (c.moveToNext()) {
                list.add(
                    SinglePatientProfile(
                        id = c.getString(idIdx),
                        name = c.getString(nameIdx),
                        age = c.getInt(ageIdx),
                        pathway = c.getString(pathwayIdx),
                        surgeryType = c.getString(surgeryIdx),
                        dischargeDate = c.getString(dischargeIdx),
                        dayPostDischarge = c.getInt(dayIdx),
                        hospitalHotline = c.getString(hotlineIdx),
                        surgicalClinicPhone = c.getString(clinicIdx),
                        caregiver = SingleCaregiverContact(
                            name = c.getString(cNameIdx),
                            relationship = c.getString(cRelIdx),
                            phone = c.getString(cPhoneIdx),
                            email = c.getString(cEmailIdx)
                        )
                    )
                )
            }
        }
        return list
    }

    fun getActivePatient(): SinglePatientProfile? {
        val db = readableDatabase
        val cursor = db.rawQuery("SELECT * FROM $TABLE_PATIENTS WHERE is_active = 1 LIMIT 1", null)
        cursor.use { c ->
            if (c.moveToFirst()) {
                val idIdx = c.getColumnIndexOrThrow("id")
                val nameIdx = c.getColumnIndexOrThrow("name")
                val ageIdx = c.getColumnIndexOrThrow("age")
                val pathwayIdx = c.getColumnIndexOrThrow("pathway")
                val surgeryIdx = c.getColumnIndexOrThrow("surgery_type")
                val dischargeIdx = c.getColumnIndexOrThrow("discharge_date")
                val dayIdx = c.getColumnIndexOrThrow("day_post_discharge")
                val hotlineIdx = c.getColumnIndexOrThrow("hospital_hotline")
                val clinicIdx = c.getColumnIndexOrThrow("surgical_clinic_phone")
                val cNameIdx = c.getColumnIndexOrThrow("caregiver_name")
                val cRelIdx = c.getColumnIndexOrThrow("caregiver_relationship")
                val cPhoneIdx = c.getColumnIndexOrThrow("caregiver_phone")
                val cEmailIdx = c.getColumnIndexOrThrow("caregiver_email")

                return SinglePatientProfile(
                    id = c.getString(idIdx),
                    name = c.getString(nameIdx),
                    age = c.getInt(ageIdx),
                    pathway = c.getString(pathwayIdx),
                    surgeryType = c.getString(surgeryIdx),
                    dischargeDate = c.getString(dischargeIdx),
                    dayPostDischarge = c.getInt(dayIdx),
                    hospitalHotline = c.getString(hotlineIdx),
                    surgicalClinicPhone = c.getString(clinicIdx),
                    caregiver = SingleCaregiverContact(
                        name = c.getString(cNameIdx),
                        relationship = c.getString(cRelIdx),
                        phone = c.getString(cPhoneIdx),
                        email = c.getString(cEmailIdx)
                    )
                )
            }
        }
        return null
    }

    fun upsertPatient(patient: SinglePatientProfile, makeActive: Boolean = false) {
        val db = writableDatabase
        if (makeActive) {
            val resetCv = ContentValues().apply { put("is_active", 0) }
            db.update(TABLE_PATIENTS, resetCv, null, null)
        }
        val cv = ContentValues().apply {
            put("id", patient.id)
            put("name", patient.name)
            put("age", patient.age)
            put("pathway", patient.pathway)
            put("surgery_type", patient.surgeryType)
            put("discharge_date", patient.dischargeDate)
            put("day_post_discharge", patient.dayPostDischarge)
            put("hospital_hotline", patient.hospitalHotline)
            put("surgical_clinic_phone", patient.surgicalClinicPhone)
            put("caregiver_name", patient.caregiver.name)
            put("caregiver_relationship", patient.caregiver.relationship)
            put("caregiver_phone", patient.caregiver.phone)
            put("caregiver_email", patient.caregiver.email)
            if (makeActive) {
                put("is_active", 1)
            }
        }
        db.insertWithOnConflict(TABLE_PATIENTS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun setActivePatient(patientId: String) {
        val db = writableDatabase
        val resetCv = ContentValues().apply { put("is_active", 0) }
        db.update(TABLE_PATIENTS, resetCv, null, null)

        val setCv = ContentValues().apply { put("is_active", 1) }
        db.update(TABLE_PATIENTS, setCv, "id = ?", arrayOf(patientId))
    }

    fun deletePatient(patientId: String) {
        val db = writableDatabase
        db.delete(TABLE_PATIENTS, "id = ?", arrayOf(patientId))
        val cursor = db.rawQuery("SELECT id FROM $TABLE_PATIENTS WHERE is_active = 1 LIMIT 1", null)
        val hasActive = cursor.use { it.moveToFirst() }
        if (!hasActive) {
            val firstCursor = db.rawQuery("SELECT id FROM $TABLE_PATIENTS LIMIT 1", null)
            val firstId = firstCursor.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
            if (firstId != null) {
                setActivePatient(firstId)
            }
        }
    }

    fun resetToDefaults() {
        val db = writableDatabase
        db.execSQL("DELETE FROM $TABLE_MEDICATIONS")
        db.execSQL("DELETE FROM $TABLE_DOSE_LOGS")
        db.execSQL("DELETE FROM $TABLE_TRIAGE_LOGS")
        db.execSQL("DELETE FROM $TABLE_SYNC_EVENTS")
        db.execSQL("DELETE FROM $TABLE_CONTACTS")
        db.execSQL("DELETE FROM $TABLE_APPOINTMENTS")
        db.execSQL("DELETE FROM $TABLE_PATIENTS")
        seedInitialData(db)
    }
}

data class CareBridgeContact(
    val id: String,
    val name: String,
    val relationshipOrRole: String,
    val phone: String,
    val type: String, // "CAREGIVER" or "HOSPITAL"
    val isPrimary: Boolean = false,
    val isEmergency: Boolean = false,
    val sortOrder: Int = 0
)

data class DoseLogEntry(
    val id: String,
    val medName: String,
    val dosage: String,
    val action: String,
    val timestamp: String
)
