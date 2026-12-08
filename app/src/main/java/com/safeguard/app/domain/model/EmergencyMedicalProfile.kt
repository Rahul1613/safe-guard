package com.safeguard.app.domain.model

/**
 * In Case of Emergency (ICE) Medical Information stored securely on-device.
 * Displayed on emergency screens and accessible without unlocking for medical responders.
 */
data class EmergencyMedicalProfile(
    val fullName: String = "",
    val bloodGroup: String = "",
    val allergies: String = "",
    val medicalConditions: String = "",
    val emergencyNotes: String = "",
    val organDonor: Boolean = false,
    val primaryDoctorPhone: String = ""
)
