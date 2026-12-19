package com.example.stats

import com.example.data.ActivePetEntity
import com.example.data.MaturedPetEntity
import com.example.reader.MonthlyReadingStats
import java.util.UUID

enum class PetSpecies(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val stageNames: List<String>,
    val frameCount: Int
) {
    INK_DRAGON(
        id = "INK_DRAGON",
        displayName = "Mặc Long",
        subtitle = "Linh Long Bóng Mực",
        stageNames = listOf("Ấu Long Trứng", "Ấu Long Sơ Sinh", "Thanh Long Học Chữ", "Mặc Long Tri Thức", "Chí Tôn Mặc Long"),
        frameCount = 2
    ),
    PAPER_FOX(
        id = "PAPER_FOX",
        displayName = "Hồ Ly Giấy",
        subtitle = "Linh Hồ Cửu Vĩ",
        stageNames = listOf("Tiểu Hồ Sơ Sinh", "Hồ Ly Đọc Sách", "Tam Vĩ Linh Hồ", "Cửu Vĩ Bạch Hồ", "Thiên Hồ Trưởng Thành"),
        frameCount = 2
    ),
    OWL_SAGE(
        id = "OWL_SAGE",
        displayName = "Cú Hiền Triết",
        subtitle = "Thủ Thư Cổ Tự",
        stageNames = listOf("Cú Non Tò Mò", "Cú Học Viện", "Cú Giữ Thư", "Học Giả Dạ Vũ", "Đại Sư Mặc Kinh"),
        frameCount = 2
    ),
    WHITE_TIGER(
        id = "WHITE_TIGER",
        displayName = "Bạch Hổ",
        subtitle = "Bạch Hổ Thư Viện",
        stageNames = listOf("Trứng Hổ Văn Mực", "Ấu Hổ Tò Mò", "Thanh Hổ Luyện Chữ", "Bạch Hổ Trấn Các", "Bạch Hổ Thư Vương"),
        frameCount = 3
    ),
    SCROLL_DRAGON(
        id = "SCROLL_DRAGON",
        displayName = "Thư Long",
        subtitle = "Thư Long Mực Tàu",
        stageNames = listOf("Trứng Long Vân", "Long Ấu Cuộn Giấy", "Văn Long Đằng Vân", "Thư Long Bút Mặc", "Thiên Long Thư Đế"),
        frameCount = 3
    ),
    XUANWU(
        id = "XUANWU",
        displayName = "Huyền Vũ",
        subtitle = "Quy Xà Trấn Kho",
        stageNames = listOf("Trứng Quy Thạch", "Ấu Quy Giữ Đèn", "Thạch Quy Minh Tự", "Huyền Quy Linh Xà", "Huyền Vũ Đế Trấn"),
        frameCount = 3
    ),
    VERMILION_BIRD(
        id = "VERMILION_BIRD",
        displayName = "Chu Tước",
        subtitle = "Hỏa Điểu Đọc Đêm",
        stageNames = listOf("Trứng Chu Tước", "Ấu Điểu Ấm Mực", "Linh Điểu Châm Đèn", "Chu Tước Tàng Kinh", "Viêm Phượng Thư Thánh"),
        frameCount = 3
    ),
    WHITE_CRANE(
        id = "WHITE_CRANE",
        displayName = "Bạch Hạc",
        subtitle = "Hạc Giấy Tiên Tri",
        stageNames = listOf("Trứng Hạc Bạch", "Ấu Hạc Gấp Giấy", "Hạc Trắng Vờn Mây", "Bạch Hạc Truyền Thư", "Tiên Hạc Thư Sứ"),
        frameCount = 3
    ),
    INK_SNAKE(
        id = "INK_SNAKE",
        displayName = "Huyền Xà",
        subtitle = "Xà Văn Cuộn Chữ",
        stageNames = listOf("Trứng Xà Cổ", "Tiểu Xà Ngậm Bút", "Mặc Xà Cuộn Thư", "Linh Xà Đọc Đêm", "Huyền Xà Thư Tôn"),
        frameCount = 3
    ),
    INK_SPIDER(
        id = "INK_SPIDER",
        displayName = "Tri Chu",
        subtitle = "Tri Chu Dệt Mạng",
        stageNames = listOf("Kén Nhện Sơ Sinh", "Ấu Chu Giăng Tơ", "Tri Chu Dệt Chữ", "Mặc Chu Thư Lưới", "Cơ Chu Thư Hoàng"),
        frameCount = 3
    );

    fun stageLabel(stage: Int): String =
        stageNames[stage.coerceIn(0, stageNames.lastIndex)]

    companion object {
        fun fromId(id: String): PetSpecies =
            entries.firstOrNull { it.id == id } ?: INK_DRAGON
    }
}

data class PetUpdateResult(
    val pet: ActivePetEntity,
    val newlyCreditedSeconds: Long,
    val newlyMatured: MaturedPetEntity? = null
)

object PetLifecycleEngine {
    const val MIN_DAILY_SECONDS = 1_800L       // 30 minutes
    const val MAX_DAILY_SECONDS = 7_200L       // 2 hours
    const val COOLDOWN_DURATION_MS = 8L * 3_600L * 1_000L // 8 hours
    const val SECONDS_PER_STAGE = 18_000L      // 5 hours
    const val MAX_STAGE = 4                    // 4 evolutions (0..4)
    const val MATURITY_SECONDS = SECONDS_PER_STAGE * MAX_STAGE // 20 hours = 72_000s
    const val DECAY_INTERVAL_MS = 48L * 3_600L * 1_000L        // 48 hours

    fun createNewPet(
        species: PetSpecies,
        nowMs: Long = System.currentTimeMillis(),
        dayKey: String = MonthlyReadingStats.dateKeyFor(nowMs)
    ): ActivePetEntity = ActivePetEntity(
        id = 1,
        speciesId = species.id,
        evolutionStage = 0,
        totalCreditedSeconds = 0L,
        dailyRawSeconds = 0L,
        dailyCreditedSeconds = 0L,
        activeDayKey = dayKey,
        cooldownUntilMs = 0L,
        lastReadAtMs = nowMs,
        lastDecayCheckAtMs = nowMs,
        isDead = false,
        isMatured = false
    )

    fun evaluateDecay(
        pet: ActivePetEntity,
        nowMs: Long = System.currentTimeMillis(),
        dayKey: String = MonthlyReadingStats.dateKeyFor(nowMs)
    ): ActivePetEntity {
        var current = pet
        // Roll over day counters if new day
        if (current.activeDayKey != dayKey) {
            current = current.copy(
                activeDayKey = dayKey,
                dailyRawSeconds = 0L,
                dailyCreditedSeconds = 0L
            )
        }
        if (current.isDead || current.isMatured) return current

        val anchorMs = if (current.lastDecayCheckAtMs > 0L) current.lastDecayCheckAtMs else current.lastReadAtMs
        if (anchorMs <= 0L) return current.copy(lastDecayCheckAtMs = nowMs)

        val elapsedSinceLast = nowMs - anchorMs
        if (elapsedSinceLast < DECAY_INTERVAL_MS) return current

        val steps = (elapsedSinceLast / DECAY_INTERVAL_MS).toInt()
        var stage = current.evolutionStage
        var totalSeconds = current.totalCreditedSeconds
        var isDead = false

        repeat(steps) {
            if (stage > 0) {
                stage -= 1
                totalSeconds = (stage * SECONDS_PER_STAGE).coerceAtLeast(0L)
            } else {
                isDead = true
                return@repeat
            }
        }

        return current.copy(
            evolutionStage = stage,
            totalCreditedSeconds = totalSeconds,
            lastDecayCheckAtMs = nowMs,
            isDead = isDead
        )
    }

    fun recordReading(
        pet: ActivePetEntity,
        deltaSeconds: Long,
        nowMs: Long = System.currentTimeMillis(),
        dayKey: String = MonthlyReadingStats.dateKeyFor(nowMs)
    ): PetUpdateResult {
        if (deltaSeconds <= 0L) {
            return PetUpdateResult(pet = evaluateDecay(pet, nowMs, dayKey), newlyCreditedSeconds = 0L)
        }

        var current = evaluateDecay(pet, nowMs, dayKey)
        if (current.isDead || current.isMatured) {
            return PetUpdateResult(pet = current, newlyCreditedSeconds = 0L)
        }

        // Update read timestamp (resets 48h decay timer)
        current = current.copy(
            lastReadAtMs = nowMs,
            lastDecayCheckAtMs = nowMs
        )

        // Check active 8-hour rest cooldown
        if (current.cooldownUntilMs > nowMs) {
            val rawUpdated = current.dailyRawSeconds + deltaSeconds
            return PetUpdateResult(
                pet = current.copy(dailyRawSeconds = rawUpdated),
                newlyCreditedSeconds = 0L
            )
        }

        // Cooldown has expired; clear it if set
        if (current.cooldownUntilMs > 0L) {
            current = current.copy(cooldownUntilMs = 0L)
        }

        val previousCredited = current.dailyCreditedSeconds
        val newRaw = current.dailyRawSeconds + deltaSeconds

        // Only credit once daily reading reaches 30 minutes (1800s); once crossed, ALL raw time counts up to 2h cap!
        val desiredCredited = if (newRaw >= MIN_DAILY_SECONDS) {
            newRaw.coerceAtMost(MAX_DAILY_SECONDS)
        } else {
            0L
        }

        val newlyCredited = (desiredCredited - previousCredited).coerceAtLeast(0L)
        var newTotal = (current.totalCreditedSeconds + newlyCredited).coerceAtMost(MATURITY_SECONDS)
        val newStage = (newTotal / SECONDS_PER_STAGE).toInt().coerceIn(0, MAX_STAGE)
        val maturedNow = newTotal >= MATURITY_SECONDS && !current.isMatured

        // Trigger 8-hour rest cooldown once hitting 2-hour daily cap
        val newCooldown = if (desiredCredited >= MAX_DAILY_SECONDS && previousCredited < MAX_DAILY_SECONDS) {
            nowMs + COOLDOWN_DURATION_MS
        } else {
            current.cooldownUntilMs
        }

        val updatedPet = current.copy(
            evolutionStage = newStage,
            totalCreditedSeconds = newTotal,
            dailyRawSeconds = newRaw,
            dailyCreditedSeconds = desiredCredited,
            cooldownUntilMs = newCooldown,
            isMatured = current.isMatured || maturedNow
        )

        val maturedRecord = if (maturedNow) {
            val species = PetSpecies.fromId(updatedPet.speciesId)
            MaturedPetEntity(
                id = "mat_${UUID.randomUUID().toString().take(10)}",
                speciesId = species.id,
                speciesName = species.displayName,
                totalHours = MATURITY_SECONDS / 3600f,
                maturedAt = nowMs
            )
        } else null

        return PetUpdateResult(
            pet = updatedPet,
            newlyCreditedSeconds = newlyCredited,
            newlyMatured = maturedRecord
        )
    }

    fun isResting(pet: ActivePetEntity, nowMs: Long = System.currentTimeMillis()): Boolean =
        !pet.isDead && !pet.isMatured && pet.cooldownUntilMs > nowMs

    fun remainingCooldownMs(pet: ActivePetEntity, nowMs: Long = System.currentTimeMillis()): Long =
        (pet.cooldownUntilMs - nowMs).coerceAtLeast(0L)
}
