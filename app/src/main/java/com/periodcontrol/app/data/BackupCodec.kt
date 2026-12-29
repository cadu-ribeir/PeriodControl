package com.periodcontrol.app.data

import com.periodcontrol.app.domain.FlowIntensity
import com.periodcontrol.app.domain.PeriodRecord
import com.periodcontrol.app.domain.PeriodRules
import com.periodcontrol.app.domain.Profile
import com.periodcontrol.app.domain.Symptom
import com.periodcontrol.app.domain.ThemeMode
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import java.time.LocalDate
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Senha errada, arquivo corrompido ou que não é um backup do app. */
class InvalidBackupException(cause: Throwable? = null) : Exception(cause)

/**
 * Backup criptografado: `PCBK1 | salt (16) | iv (12) | AES-256-GCM(json)`.
 * A chave vem da senha por PBKDF2; sem a senha não há como recuperar o conteúdo.
 */
object BackupCodec {
    const val MIN_PASSWORD_LENGTH = 8
    const val MAX_FILE_BYTES = 1_000_000

    private val MAGIC = "PCBK1".toByteArray()
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
    private const val KEY_BITS = 256
    private const val ITERATIONS = 600_000

    fun encrypt(data: UserData, password: String): ByteArray {
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val cipher = cipher(Cipher.ENCRYPT_MODE, password, salt, iv)
        return MAGIC + salt + iv + cipher.doFinal(toJson(data).toString().toByteArray())
    }

    fun decrypt(bytes: ByteArray, password: String, today: LocalDate): UserData = try {
        val header = MAGIC.size + SALT_BYTES + IV_BYTES
        require(bytes.size > header && bytes.copyOf(MAGIC.size).contentEquals(MAGIC))
        val salt = bytes.copyOfRange(MAGIC.size, MAGIC.size + SALT_BYTES)
        val iv = bytes.copyOfRange(MAGIC.size + SALT_BYTES, header)
        val plain = cipher(Cipher.DECRYPT_MODE, password, salt, iv)
            .doFinal(bytes, header, bytes.size - header)
        fromJson(JSONObject(String(plain)), today)
    } catch (e: Exception) {
        throw InvalidBackupException(e)
    }

    private fun cipher(mode: Int, password: String, salt: ByteArray, iv: ByteArray): Cipher {
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_BITS)
        val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
            updateAAD(MAGIC)
        }
    }

    private fun toJson(data: UserData) = JSONObject().apply {
        put("profile", JSONObject().apply {
            with(data.profile) {
                put("name", name)
                put("age", age)
                put("ageRecordedOn", ageRecordedOn.toString())
                put("usualCycleLength", usualCycleLength)
                put("usualPeriodLength", usualPeriodLength)
                put("notificationsEnabled", notificationsEnabled)
                put("discreetNotifications", discreetNotifications)
                put("themeMode", themeMode.name)
            }
        })
        put("periods", JSONArray(data.periods.map {
            JSONObject()
                .put("id", it.id)
                .put("startDate", it.startDate.toString())
                .put("endDate", it.endDate?.toString() ?: JSONObject.NULL)
                .put("flow", it.flow?.name ?: JSONObject.NULL)
        }))
        put("symptoms", JSONObject().apply {
            data.symptoms.forEach { (date, set) -> put(date.toString(), JSONArray(set.map { it.name })) }
        })
    }

    private fun fromJson(json: JSONObject, today: LocalDate): UserData {
        val p = json.getJSONObject("profile")
        val profile = Profile(
            name = p.getString("name"),
            age = p.getInt("age"),
            ageRecordedOn = LocalDate.parse(p.getString("ageRecordedOn")),
            usualCycleLength = p.getInt("usualCycleLength"),
            usualPeriodLength = p.getInt("usualPeriodLength"),
            notificationsEnabled = p.getBoolean("notificationsEnabled"),
            discreetNotifications = p.getBoolean("discreetNotifications"),
            themeMode = ThemeMode.valueOf(p.getString("themeMode")),
        )
        require(profile.name.isNotBlank() && profile.name.length <= Profile.MAX_NAME_LENGTH)
        require(profile.age in Profile.AGE_RANGE)
        require(profile.usualCycleLength in Profile.CYCLE_RANGE)
        require(profile.usualPeriodLength in Profile.PERIOD_RANGE)

        val array = json.getJSONArray("periods")
        val periods = List(array.length()) { i ->
            val item = array.getJSONObject(i)
            PeriodRecord(
                id = UUID.fromString(item.getString("id")).toString(),
                startDate = LocalDate.parse(item.getString("startDate")),
                endDate = item.stringOrNull("endDate")?.let(LocalDate::parse),
                flow = item.stringOrNull("flow")?.let(FlowIntensity::valueOf),
            )
        }
        require(periods.isNotEmpty() && periods.distinctBy { it.id }.size == periods.size)
        require(periods.all { PeriodRules.validate(it, periods, today) == null })

        val days = json.getJSONObject("symptoms")
        val symptoms = days.keys().asSequence().associate { key ->
            val names = days.getJSONArray(key)
            LocalDate.parse(key) to List(names.length()) { Symptom.valueOf(names.getString(it)) }.toSet()
        }
        return UserData(profile, periods, symptoms)
    }

    private fun JSONObject.stringOrNull(key: String): String? = if (isNull(key)) null else getString(key)
}
