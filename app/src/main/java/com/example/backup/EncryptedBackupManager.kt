package com.example.backup

import android.util.Base64
import com.example.data.local.DoseLogEntity
import com.example.data.local.MedicationEntity
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class RestoredBackupData(
    val exportedAtMillis: Long,
    val medications: List<MedicationEntity>,
    val doseLogs: List<DoseLogEntity>
)

object EncryptedBackupManager {
    private const val FORMAT_ID = "pillpulse-encrypted-backup-v1"
    private const val PBKDF2_ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    fun createEncryptedBackupJson(
        medications: List<MedicationEntity>,
        doseLogs: List<DoseLogEntity>,
        passphrase: String
    ): String {
        require(passphrase.length >= 6) { "Passphrase must be at least 6 characters." }

        val exportedAt = System.currentTimeMillis()
        val payloadJson = JSONObject().apply {
            put("exportedAt", exportedAt)
            put("medications", JSONArray().apply {
                medications.forEach { med ->
                    put(JSONObject().apply {
                        put("id", med.id)
                        put("name", med.name)
                        put("dosage", med.dosage)
                        put("doseAmount", med.doseAmount)
                        put("form", med.form)
                        put("instruction", med.instruction)
                        put("colorHex", med.colorHex)
                        put("reminderTimesCsv", med.reminderTimesCsv)
                        put("frequency", med.frequency)
                        put("daysOfWeekCsv", med.daysOfWeekCsv)
                        put("intervalDays", med.intervalDays)
                        put("startDateKey", med.startDateKey)
                        if (med.endDateKey != null) put("endDateKey", med.endDateKey)
                        put("stockCount", med.stockCount)
                        put("refillThreshold", med.refillThreshold)
                        put("notes", med.notes)
                        put("active", med.active)
                        put("createdAtMillis", med.createdAtMillis)
                    })
                }
            })
            put("doseLogs", JSONArray().apply {
                doseLogs.forEach { log ->
                    put(JSONObject().apply {
                        put("id", log.id)
                        put("medicationId", log.medicationId)
                        put("dateKey", log.dateKey)
                        put("scheduledTime", log.scheduledTime)
                        put("status", log.status)
                        put("actionTimeMillis", log.actionTimeMillis)
                    })
                }
            })
        }.toString()

        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }

        val secretKey = deriveAesKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(payloadJson.toByteArray(StandardCharsets.UTF_8))

        val envelope = JSONObject().apply {
            put("format", FORMAT_ID)
            put("exportedAt", exportedAt)
            put("medicationCount", medications.size)
            put("doseLogCount", doseLogs.size)
            put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
            put("ciphertext", Base64.encodeToString(ciphertext, Base64.NO_WRAP))
        }
        return envelope.toString(2)
    }

    fun decryptBackupJson(
        encryptedJson: String,
        passphrase: String
    ): RestoredBackupData {
        require(passphrase.isNotBlank()) { "Enter your backup passphrase to decrypt." }

        val envelope = JSONObject(encryptedJson)
        val format = envelope.optString("format", "")
        require(format == FORMAT_ID) { "Unsupported or unrecognized backup file." }

        val salt = Base64.decode(envelope.getString("salt"), Base64.NO_WRAP)
        val iv = Base64.decode(envelope.getString("iv"), Base64.NO_WRAP)
        val ciphertext = Base64.decode(envelope.getString("ciphertext"), Base64.NO_WRAP)

        val secretKey = deriveAesKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val plainBytes = try {
            cipher.doFinal(ciphertext)
        } catch (e: Exception) {
            throw IllegalArgumentException("Incorrect passphrase or corrupted backup file.", e)
        }

        val payload = JSONObject(String(plainBytes, StandardCharsets.UTF_8))
        val exportedAt = payload.optLong("exportedAt", System.currentTimeMillis())

        val medsArray = payload.getJSONArray("medications")
        val meds = buildList {
            for (i in 0 until medsArray.length()) {
                val obj = medsArray.getJSONObject(i)
                add(
                    MedicationEntity(
                        id = obj.getLong("id"),
                        name = obj.getString("name"),
                        dosage = obj.getString("dosage"),
                        doseAmount = obj.optInt("doseAmount", 1),
                        form = obj.optString("form", "TABLET"),
                        instruction = obj.optString("instruction", "ANY_TIME"),
                        colorHex = obj.optLong("colorHex", 0xFF0C6A6CL),
                        reminderTimesCsv = obj.getString("reminderTimesCsv"),
                        frequency = obj.optString("frequency", "DAILY"),
                        daysOfWeekCsv = obj.optString("daysOfWeekCsv", "1,2,3,4,5,6,7"),
                        intervalDays = obj.optInt("intervalDays", 1),
                        startDateKey = obj.getString("startDateKey"),
                        endDateKey = obj.optString("endDateKey", "").ifBlank { null },
                        stockCount = obj.optInt("stockCount", 0),
                        refillThreshold = obj.optInt("refillThreshold", 5),
                        notes = obj.optString("notes", ""),
                        active = obj.optBoolean("active", true),
                        createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis())
                    )
                )
            }
        }

        val logsArray = payload.getJSONArray("doseLogs")
        val logs = buildList {
            for (i in 0 until logsArray.length()) {
                val obj = logsArray.getJSONObject(i)
                add(
                    DoseLogEntity(
                        id = obj.getLong("id"),
                        medicationId = obj.getLong("medicationId"),
                        dateKey = obj.getString("dateKey"),
                        scheduledTime = obj.getString("scheduledTime"),
                        status = obj.getString("status"),
                        actionTimeMillis = obj.optLong("actionTimeMillis", System.currentTimeMillis())
                    )
                )
            }
        }

        return RestoredBackupData(
            exportedAtMillis = exportedAt,
            medications = meds,
            doseLogs = logs
        )
    }

    private fun deriveAesKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_BITS)
        val encoded = factory.generateSecret(spec).encoded
        return SecretKeySpec(encoded, "AES")
    }
}
