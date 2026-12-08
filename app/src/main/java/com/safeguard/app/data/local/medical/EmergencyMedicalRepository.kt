package com.safeguard.app.data.local.medical

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.safeguard.app.domain.model.EmergencyMedicalProfile
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.medicalDataStore by preferencesDataStore(name = "emergency_medical_profile")

@Singleton
class EmergencyMedicalRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val keyName = stringPreferencesKey("medical_full_name")
    private val keyBlood = stringPreferencesKey("medical_blood_group")
    private val keyAllergies = stringPreferencesKey("medical_allergies")
    private val keyConditions = stringPreferencesKey("medical_conditions")
    private val keyNotes = stringPreferencesKey("medical_notes")
    private val keyDonor = booleanPreferencesKey("medical_organ_donor")
    private val keyDoctor = stringPreferencesKey("medical_doctor_phone")

    val medicalProfileFlow: Flow<EmergencyMedicalProfile> = context.medicalDataStore.data.map { prefs ->
        EmergencyMedicalProfile(
            fullName = prefs[keyName] ?: "",
            bloodGroup = prefs[keyBlood] ?: "Not Specified",
            allergies = prefs[keyAllergies] ?: "None",
            medicalConditions = prefs[keyConditions] ?: "None",
            emergencyNotes = prefs[keyNotes] ?: "",
            organDonor = prefs[keyDonor] ?: false,
            primaryDoctorPhone = prefs[keyDoctor] ?: ""
        )
    }

    suspend fun saveMedicalProfile(profile: EmergencyMedicalProfile) {
        context.medicalDataStore.edit { prefs ->
            prefs[keyName] = profile.fullName
            prefs[keyBlood] = profile.bloodGroup
            prefs[keyAllergies] = profile.allergies
            prefs[keyConditions] = profile.medicalConditions
            prefs[keyNotes] = profile.emergencyNotes
            prefs[keyDonor] = profile.organDonor
            prefs[keyDoctor] = profile.primaryDoctorPhone
        }
    }
}
