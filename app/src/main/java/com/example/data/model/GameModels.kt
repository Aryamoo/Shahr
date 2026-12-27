package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole(val key: String, val labelFa: String) {
    CITIZEN("citizen", "شهروند"),
    MAYOR("mayor", "شهردار"),
    LEADER("leader", "رهبر");

    companion object {
        fun fromKey(raw: String?): UserRole =
            entries.firstOrNull { it.key == raw } ?: CITIZEN
    }
}

enum class AccountStatus(val key: String, val labelFa: String) {
    ACTIVE("active", "فعال"),
    MUTED("muted", "سکوت موقت"),
    BANNED("banned", "مسدود");

    companion object {
        fun fromKey(raw: String?): AccountStatus =
            entries.firstOrNull { it.key == raw } ?: ACTIVE
    }
}

enum class VillageBiome(val key: String, val labelFa: String, val descFa: String) {
    ZAGROS("zagros", "کوهستان زاگرس", "بلوط، چشمه‌های خنک و هوای معتدل"),
    DESERT_OASIS("desert_oasis", "واحه کویری", "نخلستان، بادگیرها و آسمان پرستاره"),
    CASPIAN_GROVE("caspian_grove", "باغ خزر", "سبز و پرباران با محصول زیتون فراوان"),
    KHORASAN_PLAIN("khorasan_plain", "دشت خراسان", "خاک حاصلخیز و مهد زعفران طلایی");

    companion object {
        fun fromKey(raw: String?): VillageBiome =
            entries.firstOrNull { it.key == raw } ?: ZAGROS
    }
}

enum class VillageSeason(val key: String, val labelFa: String) {
    SPRING("spring", "بهار"),
    SUMMER("summer", "تابستان"),
    AUTUMN("autumn", "پاییز"),
    WINTER("winter", "زمستان");

    companion object {
        fun fromKey(raw: String?): VillageSeason =
            entries.firstOrNull { it.key == raw } ?: SPRING
    }
}

enum class VillageWeather(val key: String, val labelFa: String) {
    SUNNY("sunny", "آفتابی"),
    BREEZY("breezy", "نسیم ملایم"),
    RAINY("rainy", "بارانی"),
    SNOWY("snowy", "برفی"),
    DUSTY("dusty", "غبارآلود");

    companion object {
        fun fromKey(raw: String?): VillageWeather =
            entries.firstOrNull { it.key == raw } ?: SUNNY
    }
}

enum class CropType(
    val key: String,
    val labelFa: String,
    val seedCost: Long,
    val growDurationMs: Long,
    val harvestCoins: Long,
    val harvestScore: Long,
    val harvestXp: Long,
    val harvestYield: Long,
    val energyCost: Long
) {
    NONE("none", "خالی", 0L, 0L, 0L, 0L, 0L, 0L, 0L),
    WHEAT("wheat", "گندم", 15L, 25_000L, 38L, 8L, 12L, 3L, 8L),
    SAFFRON("saffron", "زعفران", 40L, 45_000L, 95L, 18L, 25L, 2L, 12L),
    OLIVE("olive", "زیتون", 28L, 35_000L, 65L, 12L, 16L, 3L, 10L),
    POMEGRANATE("pomegranate", "انار", 35L, 40_000L, 80L, 15L, 20L, 3L, 10L);

    companion object {
        val plantable: List<CropType> = listOf(WHEAT, SAFFRON, OLIVE, POMEGRANATE)
        fun fromKey(raw: String?): CropType =
            entries.firstOrNull { it.key == raw } ?: NONE
    }
}

enum class BuildingType(
    val key: String,
    val labelFa: String,
    val shortDescFa: String,
    val buildCost: Long,
    val buildScore: Long,
    val buildXp: Long,
    val maxLevel: Long = 10L
) {
    NONE("none", "خالی", "زمین آماده ساخت یا کشت", 0L, 0L, 0L, 0L),
    HOUSE("house", "کوشک خشتی", "اقامتگاه اصلی و افزایش اعتبار روستا", 90L, 20L, 25L, 20L),
    WINDCATCHER("windcatcher", "بادگیر یزدی", "خنک‌سازی محله و پاداش انرژی روزانه", 140L, 30L, 35L, 10L),
    GRANARY("granary", "انبار غله", "ذخیره گندم و بهره‌وری بیشتر مزرعه", 110L, 22L, 28L, 10L),
    BAZAAR("bazaar", "بازارچه سنتی", "تجارت محلی و رشد اقتصاد روستا", 180L, 40L, 45L, 10L),
    FOUNTAIN("fountain", "حوض و فواره", "صفای حیاط و امتیاز اجتماعی بالا", 85L, 25L, 20L, 10L),
    WELL("well", "چاه آب", "آبیاری آسان‌تر زمین‌های اطراف", 70L, 16L, 20L, 10L),
    GARDEN("garden", "باغچه انار", "درختان سایه‌دار و فضای سبز سنتی", 60L, 18L, 18L, 10L);

    fun upgradeCost(currentLevel: Long): Long =
        ((buildCost.coerceAtLeast(60L)) * (currentLevel + 1L) * 3L) / 4L

    companion object {
        val buildable: List<BuildingType> = listOf(HOUSE, WINDCATCHER, GRANARY, BAZAAR, FOUNTAIN, WELL, GARDEN)
        fun fromKey(raw: String?): BuildingType =
            entries.firstOrNull { it.key == raw } ?: NONE
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfilePrivate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val fullName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val role: String = UserRole.CITIZEN.key,
    val villageId: String = "",
    val coins: Long = 250L,
    val score: Long = 0L,
    val xp: Long = 0L,
    val energy: Long = 100L,
    val wheat: Long = 0L,
    val saffron: Long = 0L,
    val olive: Long = 0L,
    val pomegranate: Long = 0L,
    val houseLevel: Long = 1L,
    val accountStatus: String = AccountStatus.ACTIVE.key,
    val mutedUntilMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRole: UserRole get() = UserRole.fromKey(role)
    val parsedStatus: AccountStatus get() = AccountStatus.fromKey(accountStatus)
    val mutedActive: Boolean
        get() = parsedStatus == AccountStatus.MUTED && mutedUntilMs > System.currentTimeMillis()
}

@Keep
@IgnoreExtraProperties
data class Village(
    @DocumentId val id: String = "",
    val villageId: String = "",
    val name: String = "",
    val code: String = "",
    val leaderId: String = "",
    val mayorId: String = "",
    val biome: String = VillageBiome.ZAGROS.key,
    val season: String = VillageSeason.SPRING.key,
    val weather: String = VillageWeather.SUNNY.key,
    val budget: Long = 1200L,
    val publicPlotQuota: Long = 6L,
    val publicPlotsAllocated: Long = 0L,
    val taxRate: Long = 5L,
    val rulesNote: String = "همکاری با همسایه‌ها و آبیاری مزرعه پاداش اجتماعی دارد.",
    val stateVersion: Long = 1L,
    val memberCount: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedBiome: VillageBiome get() = VillageBiome.fromKey(biome)
    val parsedSeason: VillageSeason get() = VillageSeason.fromKey(season)
    val parsedWeather: VillageWeather get() = VillageWeather.fromKey(weather)
}

@Keep
@IgnoreExtraProperties
data class Plot(
    @DocumentId val id: String = "",
    val villageId: String = "",
    val gridX: Long = 0L,
    val gridY: Long = 0L,
    val ownerId: String = "",
    val ownerName: String = "",
    val status: String = "empty_public",
    val landLevel: Long = 1L,
    val cropType: String = CropType.NONE.key,
    val plantedAtMs: Long = 0L,
    val readyAtMs: Long = 0L,
    val watered: Boolean = false,
    val houseLevel: Long = 0L,
    val priceCoins: Long = 120L,
    val buildingType: String = BuildingType.NONE.key,
    val buildingLevel: Long = 0L,
    val swappedWith: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedCrop: CropType get() = CropType.fromKey(cropType)
    val parsedBuilding: BuildingType get() = BuildingType.fromKey(buildingType)
    val effectiveBuilding: BuildingType
        get() = when {
            parsedBuilding != BuildingType.NONE -> parsedBuilding
            houseLevel > 0L -> BuildingType.HOUSE
            else -> BuildingType.NONE
        }
    val effectiveBuildingLevel: Long
        get() = when {
            parsedBuilding != BuildingType.NONE && buildingLevel > 0L -> buildingLevel
            houseLevel > 0L -> houseLevel
            else -> 0L
        }
    val hasBuilding: Boolean get() = effectiveBuilding != BuildingType.NONE
    val hasCrop: Boolean get() = parsedCrop != CropType.NONE
    val isEmptyBuildable: Boolean get() = !hasBuilding && !hasCrop
    val publicEmpty: Boolean get() = status == "empty_public"
    val plotDocId: String get() = "plot_${gridX}_${gridY}"
    fun readyForHarvest(nowMs: Long = System.currentTimeMillis()): Boolean =
        parsedCrop != CropType.NONE && nowMs >= readyAtMs
}

@Keep
@IgnoreExtraProperties
data class LedgerEntry(
    @DocumentId val id: String = "",
    val villageId: String = "",
    val idempotencyKey: String = "",
    val actorId: String = "",
    val targetUserId: String = "",
    val entryType: String = "",
    val coinsDelta: Long = 0L,
    val scoreDelta: Long = 0L,
    val budgetDelta: Long = 0L,
    val reason: String = "",
    val correlationId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VillageEvent(
    @DocumentId val id: String = "",
    val villageId: String = "",
    val title: String = "",
    val description: String = "",
    val eventCategory: String = "festival",
    val rewardCoins: Long = 0L,
    val rewardScore: Long = 0L,
    val entryFee: Long = 0L,
    val status: String = "active",
    val participantCount: Long = 0L,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Lottery(
    @DocumentId val id: String = "",
    val villageId: String = "",
    val title: String = "",
    val prizeCoins: Long = 0L,
    val ticketPrice: Long = 0L,
    val status: String = "open",
    val ticketCount: Long = 0L,
    val winnerId: String = "",
    val winnerName: String = "",
    val drawSeed: String = "",
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Proposal(
    @DocumentId val id: String = "",
    val villageId: String = "",
    val title: String = "",
    val description: String = "",
    val proposalType: String = "project",
    val votesYes: Long = 0L,
    val votesNo: Long = 0L,
    val status: String = "open",
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Punishment(
    @DocumentId val id: String = "",
    val villageId: String = "",
    val targetUserId: String = "",
    val targetName: String = "",
    val issuedBy: String = "",
    val issuedByRole: String = UserRole.MAYOR.key,
    val punishmentType: String = "fine",
    val durationHours: Long = 0L,
    val fineCoins: Long = 0L,
    val reason: String = "",
    val appealText: String = "",
    val status: String = "active",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CitizenRequest(
    @DocumentId val id: String = "",
    val villageId: String = "",
    val requesterId: String = "",
    val requesterName: String = "",
    val requestType: String = "public_plot",
    val description: String = "",
    val status: String = "pending",
    val reviewNote: String = "",
    val reviewedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val villageId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderRole: String = UserRole.CITIZEN.key,
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VillageNotification(
    @DocumentId val id: String = "",
    val villageId: String = "",
    val recipientId: String = "all",
    val title: String = "",
    val body: String = "",
    val category: String = "info",
    val readFlag: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val villageId: String = "",
    val actorId: String = "",
    val actorRole: String = UserRole.LEADER.key,
    val action: String = "",
    val targetId: String = "",
    val reason: String = "",
    val twoFactorConfirmed: Boolean = false,
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoleAssignment(
    @DocumentId val id: String = "",
    val villageId: String = "",
    val targetUserId: String = "",
    val previousRole: String = UserRole.CITIZEN.key,
    val newRole: String = UserRole.CITIZEN.key,
    val assignedBy: String = "",
    val reason: String = "",
    val twoFactorConfirmed: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)
