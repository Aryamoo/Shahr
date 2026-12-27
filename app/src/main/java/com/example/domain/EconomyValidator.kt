package com.example.domain

import com.example.data.model.CropType
import com.example.data.model.Plot
import java.security.MessageDigest
import java.util.UUID

object EconomyValidator {

    const val PLOT_GRID_SIZE = 4
    const val HOUSE_UPGRADE_BASE_COST = 90L

    fun houseUpgradeCost(currentLevel: Long): Long = HOUSE_UPGRADE_BASE_COST * (currentLevel + 1L)

    fun plotDocId(gridX: Long, gridY: Long): String = "plot_${gridX}_${gridY}"

    fun newIdempotencyKey(prefix: String): String {
        val clean = prefix.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(24)
        val suffix = UUID.randomUUID().toString().replace("-", "").take(16)
        return "${clean}_${suffix}"
    }

    fun newEventId(): String = "ev_${UUID.randomUUID().toString().replace("-", "")}"

    fun newCorrelationId(): String = "corr_${UUID.randomUUID().toString().replace("-", "").take(20)}"

    fun canPurchasePlot(plot: Plot, existingPlots: List<Plot>, userCoins: Long): Result<Unit> {
        if (plot.gridX !in 0L until PLOT_GRID_SIZE.toLong() || plot.gridY !in 0L until PLOT_GRID_SIZE.toLong()) {
            return Result.failure(IllegalArgumentException("مختصات زمین خارج از محدوده روستا است."))
        }
        val occupied = existingPlots.any {
            it.gridX == plot.gridX && it.gridY == plot.gridY && !it.publicEmpty
        }
        if (occupied || !plot.publicEmpty) {
            return Result.failure(IllegalStateException("این قطعه زمین قبلاً واگذار شده است."))
        }
        if (userCoins < plot.priceCoins) {
            return Result.failure(IllegalStateException("سکه کافی برای خرید این زمین ندارید."))
        }
        return Result.success(Unit)
    }

    fun canAllocatePublicPlot(
        plot: Plot,
        publicPlotsAllocated: Long,
        publicPlotQuota: Long
    ): Result<Unit> {
        if (!plot.publicEmpty) {
            return Result.failure(IllegalStateException("فقط زمین عمومی خالی قابل تخصیص است."))
        }
        if (publicPlotsAllocated >= publicPlotQuota) {
            return Result.failure(IllegalStateException("سهمیه تخصیص زمین عمومی روستا پر شده است."))
        }
        return Result.success(Unit)
    }

    fun canPlant(crop: CropType, plot: Plot, userCoins: Long, userEnergy: Long): Result<Unit> {
        if (crop == CropType.NONE) {
            return Result.failure(IllegalArgumentException("لطفاً یک محصول معتبر انتخاب کنید."))
        }
        if (plot.parsedCrop != CropType.NONE) {
            return Result.failure(IllegalStateException("روی این زمین هم‌اکنون محصول کاشته شده است."))
        }
        if (userCoins < crop.seedCost) {
            return Result.failure(IllegalStateException("سکه کافی برای خرید بذر ${crop.labelFa} ندارید."))
        }
        if (userEnergy < crop.energyCost) {
            return Result.failure(IllegalStateException("انرژی کافی برای کاشت ندارید."))
        }
        return Result.success(Unit)
    }

    fun canUpgradeHouse(currentLevel: Long, userCoins: Long): Result<Long> {
        if (currentLevel >= 20L) {
            return Result.failure(IllegalStateException("خانه به حداکثر سطح رسیده است."))
        }
        val cost = houseUpgradeCost(currentLevel)
        if (userCoins < cost) {
            return Result.failure(IllegalStateException("برای ارتقا به سطح ${currentLevel + 1} به $cost سکه نیاز است."))
        }
        return Result.success(cost)
    }

    /**
     * Deterministic, auditable lottery winner selection using SHA-256(seed | ticketCount).
     * Both citizens and auditors can re-compute the winner index from the recorded seed.
     */
    fun pickAuditableWinnerIndex(seed: String, ticketCount: Int): Int {
        require(ticketCount > 0) { "تعداد بلیت‌ها باید بزرگ‌تر از صفر باشد." }
        val input = "$seed|$ticketCount".toByteArray(Charsets.UTF_8)
        val digest = MessageDigest.getInstance("SHA-256").digest(input)
        var value = 0L
        for (i in 0 until 8) {
            value = (value shl 8) or (digest[i].toLong() and 0xFFL)
        }
        val positive = value and Long.MAX_VALUE
        return (positive % ticketCount.toLong()).toInt()
    }

    fun sha256Hex(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun computeRewardSignal(
        economicDelta: Double,
        socialDelta: Double,
        growthDelta: Double
    ): Triple<Double, Double, Double> {
        val eco = (economicDelta * 0.4).coerceIn(-100.0, 100.0)
        val soc = (socialDelta * 0.35).coerceIn(-50.0, 100.0)
        val grw = (growthDelta * 0.25).coerceIn(-50.0, 100.0)
        return Triple(eco, soc, grw)
    }

    fun generateVillageCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val hash = sha256Hex(UUID.randomUUID().toString())
        return buildString {
            for (i in 0 until 6) {
                val idx = hash[i].digitToInt(16) + hash[i + 6].digitToInt(16)
                append(chars[idx % chars.length])
            }
        }
    }
}
