package com.carebridge.app.data

import com.carebridge.app.*
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

/**
 * CareBridge Hospital EHR / FHIR R4 Cloud Synchronizer
 * Generates HL7 FHIR (Fast Healthcare Interoperability Resources) R4 compliant
 * bundles for bidirectional sync with hospital electronic health record systems (e.g. Epic, Cerner).
 */
object CareBridgeFhirSync {

    /**
     * Serializes the current patient profile, recovery medications, and triage assessments
     * into a fully compliant HL7 FHIR R4 JSON Transaction Bundle.
     */
    fun buildFhirR4Bundle(
        patient: SinglePatientProfile,
        medications: List<SingleMedication>,
        triageLogs: List<SingleTriageLogEntry>
    ): String {
        val root = JSONObject()
        root.put("resourceType", "Bundle")
        root.put("id", "carebridge-sync-" + UUID.randomUUID().toString().take(8))
        root.put("type", "transaction")
        root.put("timestamp", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).format(Date()))

        val entries = JSONArray()

        // 1. FHIR Patient Resource
        val patientResource = JSONObject().apply {
            put("resourceType", "Patient")
            put("id", patient.id)
            put("active", true)

            val identifiers = JSONArray().apply {
                put(JSONObject().apply {
                    put("use", "usual")
                    put("system", "urn:oid:carebridge:mrn")
                    put("value", patient.id)
                })
            }
            put("identifier", identifiers)

            val names = JSONArray().apply {
                put(JSONObject().apply {
                    put("use", "official")
                    put("family", patient.name.substringAfterLast(" "))
                    put("given", JSONArray().apply { put(patient.name.substringBeforeLast(" ")) })
                })
            }
            put("name", names)

            val contacts = JSONArray().apply {
                put(JSONObject().apply {
                    put("relationship", JSONArray().apply {
                        put(JSONObject().apply {
                            put("text", patient.caregiver.relationship)
                        })
                    })
                    put("name", JSONObject().apply {
                        put("text", patient.caregiver.name)
                    })
                    put("telecom", JSONArray().apply {
                        put(JSONObject().apply {
                            put("system", "phone")
                            put("value", patient.caregiver.phone)
                        })
                    })
                })
            }
            put("contact", contacts)
        }
        entries.put(wrapEntry("Patient/${patient.id}", "PUT", patientResource))

        // 2. FHIR CarePlan Resource
        val carePlanResource = JSONObject().apply {
            put("resourceType", "CarePlan")
            put("id", "cp-${patient.id}")
            put("status", "active")
            put("intent", "order")
            put("title", patient.pathway)
            put("description", "Post-Discharge Recovery Protocol for ${patient.surgeryType}")
            put("subject", JSONObject().apply { put("reference", "Patient/${patient.id}") })
            put("created", "2026-10-18T10:00:00Z")
        }
        entries.put(wrapEntry("CarePlan/cp-${patient.id}", "PUT", carePlanResource))

        // 3. FHIR MedicationRequest Resources
        medications.forEach { med ->
            val medResource = JSONObject().apply {
                put("resourceType", "MedicationRequest")
                put("id", med.id)
                put("status", if (med.status == SingleMedicationStatus.TAKEN) "completed" else "active")
                put("intent", "order")
                put("subject", JSONObject().apply { put("reference", "Patient/${patient.id}") })

                put("medicationCodeableConcept", JSONObject().apply {
                    put("text", "${med.name} ${med.dosage}")
                    put("coding", JSONArray().apply {
                        put(JSONObject().apply {
                            put("system", "http://www.nlm.nih.gov/research/umls/rxnorm")
                            put("display", med.name)
                        })
                    })
                })

                val dosageList = JSONArray().apply {
                    put(JSONObject().apply {
                        put("text", med.instructions)
                        put("timing", JSONObject().apply {
                            put("code", JSONObject().apply {
                                put("text", med.frequency)
                            })
                        })
                        if (med.lastTakenTimestamp != null) {
                            put("additionalInstruction", JSONArray().apply {
                                put(JSONObject().apply {
                                    put("text", "Last dose logged: ${med.lastTakenTimestamp}")
                                })
                            })
                        }
                    })
                }
                put("dosageInstruction", dosageList)
            }
            entries.put(wrapEntry("MedicationRequest/${med.id}", "PUT", medResource))
        }

        // 4. FHIR Observation Resources (Triage Evaluations)
        triageLogs.forEach { log ->
            val obsResource = JSONObject().apply {
                put("resourceType", "Observation")
                put("id", log.id)
                put("status", "final")
                put("subject", JSONObject().apply { put("reference", "Patient/${patient.id}") })
                put("effectiveDateTime", log.timestamp)

                // Clinical Coding (LOINC / SNOMED)
                val code = when {
                    log.primarySymptom.contains("Fever", ignoreCase = true) || log.primarySymptom.contains("Temperature", ignoreCase = true) -> {
                        JSONObject().apply {
                            put("coding", JSONArray().apply {
                                put(JSONObject().apply {
                                    put("system", "http://loinc.org")
                                    put("code", "8310-5")
                                    put("display", "Body temperature")
                                })
                            })
                            put("text", "Post-op Thermal Regulation")
                        }
                    }
                    log.primarySymptom.contains("Pain", ignoreCase = true) -> {
                        JSONObject().apply {
                            put("coding", JSONArray().apply {
                                put(JSONObject().apply {
                                    put("system", "http://loinc.org")
                                    put("code", "72514-3")
                                    put("display", "Pain severity score")
                                })
                            })
                            put("text", "Incision Pain Scale Assessment")
                        }
                    }
                    else -> {
                        JSONObject().apply {
                            put("coding", JSONArray().apply {
                                put(JSONObject().apply {
                                    put("system", "http://snomed.info/sct")
                                    put("code", "282291009")
                                    put("display", "Surgical wound healing observation")
                                })
                            })
                            put("text", log.primarySymptom)
                        }
                    }
                }
                put("code", code)

                // Interpretation (Tier 1 = Normal, Tier 2 = Abnormal, Tier 3 = Critical Alert)
                val interpCode = when (log.tier) {
                    SingleTriageTier.TIER_1_NORMAL -> "N"
                    SingleTriageTier.TIER_2_MONITOR -> "A"
                    SingleTriageTier.TIER_3_URGENT -> "CR"
                }
                put("interpretation", JSONArray().apply {
                    put(JSONObject().apply {
                        put("coding", JSONArray().apply {
                            put(JSONObject().apply {
                                put("system", "http://terminology.hl7.org/CodeSystem/v3-ObservationInterpretation")
                                put("code", interpCode)
                                put("display", log.tier.label)
                            })
                        })
                    })
                })

                put("valueString", log.specificFindings.joinToString("; "))
                put("note", JSONArray().apply {
                    put(JSONObject().apply { put("text", log.clinicalGuidance) })
                })
            }
            entries.put(wrapEntry("Observation/${log.id}", "PUT", obsResource))
        }

        root.put("entry", entries)
        return root.toString(2)
    }

    private fun wrapEntry(fullUrl: String, method: String, resource: JSONObject): JSONObject {
        return JSONObject().apply {
            put("fullUrl", "urn:uuid:${UUID.randomUUID()}")
            put("resource", resource)
            put("request", JSONObject().apply {
                put("method", method)
                put("url", fullUrl)
            })
        }
    }
}
