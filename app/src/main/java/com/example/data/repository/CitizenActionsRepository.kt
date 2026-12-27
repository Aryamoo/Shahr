package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.CropType
import com.example.data.model.Lottery
import com.example.data.model.Plot
import com.example.data.model.Proposal
import com.example.data.model.Punishment
import com.example.data.model.UserProfile
import com.example.data.model.Village
import com.example.data.model.VillageEvent
import com.example.domain.EconomyValidator
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.UUID

class CitizenActionsRepository(
    private val db: FirebaseFirestore,
    private val events: ShahryarEventWriter
) {
    private val auth = Firebase.auth

    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("ابتدا با گوگل وارد شوید.")

    private fun vDoc(villageId: String) = db.collection("villages").document(villageId)

    suspend fun plantCrop(
        village: Village,
        user: UserProfile,
        plot: Plot,
        crop: CropType
    ): Result<Unit> {
        EconomyValidator.canPlant(crop, plot, user.coins, user.energy).onFailure { return Result.failure(it) }
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        val path = "villages/${village.villageId}/plots/${plot.plotDocId}"
        return try {
            val now = System.currentTimeMillis()
            val readyAt = now + crop.growDurationMs
            val corrId = EconomyValidator.newCorrelationId()
            val idemKey = EconomyValidator.newIdempotencyKey("plant_${plot.gridX}_${plot.gridY}")
            val taxAmount = ((crop.seedCost * village.taxRate) / 100L).coerceAtLeast(1L)

            val batch = db.batch()
            batch.update(
                vDoc(village.villageId).collection("plots").document(plot.plotDocId),
                mapOf(
                    "cropType" to crop.key,
                    "plantedAtMs" to now,
                    "readyAtMs" to readyAt,
                    "watered" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "coins" to (user.coins - crop.seedCost).coerceAtLeast(0L),
                    "energy" to (user.energy - crop.energyCost).coerceAtLeast(0L),
                    "xp" to (user.xp + 5L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                vDoc(village.villageId),
                mapOf(
                    "budget" to (village.budget + taxAmount),
                    "stateVersion" to (village.stateVersion + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                events.ledgerDocRef(village.villageId, idemKey),
                events.buildLedgerMap(
                    village.villageId, idemKey, uid, uid, "seed_purchase",
                    coinsDelta = -crop.seedCost, scoreDelta = 0L, budgetDelta = taxAmount,
                    reason = "خرید بذر ${crop.labelFa} در قطعه (${plot.gridX},${plot.gridY})",
                    correlationId = corrId
                )
            )
            events.appendEventBundle(
                batch = batch,
                villageId = village.villageId,
                actorId = uid,
                actorRole = user.role,
                eventType = "plot.planted.v1",
                entityType = "plot",
                entityId = plot.plotDocId,
                action = "plant",
                actionParams = mapOf("crop" to crop.key, "gridX" to plot.gridX, "gridY" to plot.gridY),
                stateBefore = mapOf("cropType" to plot.cropType, "coins" to user.coins, "energy" to user.energy),
                stateAfter = mapOf("cropType" to crop.key, "coins" to (user.coins - crop.seedCost), "energy" to (user.energy - crop.energyCost)),
                context = events.buildContextMap(village, user),
                rewards = mapOf("xp" to 5L, "budget" to taxAmount),
                cost = mapOf("coins" to crop.seedCost, "energy" to crop.energyCost),
                semanticLabel = "farming_decision",
                economicReward = -crop.seedCost.toDouble() * 0.2,
                growthReward = 6.0,
                correlationId = corrId
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun harvestCrop(
        village: Village,
        user: UserProfile,
        plot: Plot
    ): Result<String> {
        val crop = plot.parsedCrop
        if (crop == CropType.NONE) return Result.failure(IllegalStateException("محصولی برای برداشت وجود ندارد."))
        if (!plot.readyForHarvest()) return Result.failure(IllegalStateException("محصول هنوز آماده برداشت نیست."))
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        val path = "villages/${village.villageId}/plots/${plot.plotDocId}"
        return try {
            val bonusMultiplier = if (plot.watered) 1.25 else 1.0
            val coinsGain = (crop.harvestCoins * bonusMultiplier).toLong() + (plot.landLevel - 1L) * 8L
            val scoreGain = crop.harvestScore + if (plot.watered) 3L else 0L
            val xpGain = crop.harvestXp
            val yieldGain = crop.harvestYield + if (plot.watered) 1L else 0L
            val corrId = EconomyValidator.newCorrelationId()
            val idemKey = EconomyValidator.newIdempotencyKey("harvest_${plot.gridX}_${plot.gridY}")

            val cropFieldUpdate = when (crop) {
                CropType.WHEAT -> "wheat" to (user.wheat + yieldGain)
                CropType.SAFFRON -> "saffron" to (user.saffron + yieldGain)
                CropType.OLIVE -> "olive" to (user.olive + yieldGain)
                CropType.POMEGRANATE -> "pomegranate" to (user.pomegranate + yieldGain)
                CropType.NONE -> "wheat" to user.wheat
            }

            val batch = db.batch()
            batch.update(
                vDoc(village.villageId).collection("plots").document(plot.plotDocId),
                mapOf(
                    "cropType" to CropType.NONE.key,
                    "plantedAtMs" to 0L,
                    "readyAtMs" to 0L,
                    "watered" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "coins" to (user.coins + coinsGain),
                    "score" to (user.score + scoreGain),
                    "xp" to (user.xp + xpGain),
                    "energy" to (user.energy + 6L).coerceAtMost(100L),
                    cropFieldUpdate,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                events.ledgerDocRef(village.villageId, idemKey),
                events.buildLedgerMap(
                    village.villageId, idemKey, uid, uid, "harvest_reward",
                    coinsDelta = coinsGain, scoreDelta = scoreGain, budgetDelta = 0L,
                    reason = "برداشت $yieldGain واحد ${crop.labelFa}" + if (plot.watered) " (آبیاری‌شده)" else "",
                    correlationId = corrId
                )
            )
            events.appendEventBundle(
                batch = batch,
                villageId = village.villageId,
                actorId = uid,
                actorRole = user.role,
                eventType = "plot.harvested.v1",
                entityType = "plot",
                entityId = plot.plotDocId,
                action = "harvest",
                actionParams = mapOf("crop" to crop.key, "watered" to plot.watered, "yield" to yieldGain),
                stateBefore = mapOf("cropType" to crop.key, "coins" to user.coins, "score" to user.score),
                stateAfter = mapOf("cropType" to "none", "coins" to (user.coins + coinsGain), "score" to (user.score + scoreGain)),
                context = events.buildContextMap(village, user),
                rewards = mapOf("coins" to coinsGain, "score" to scoreGain, "xp" to xpGain, crop.key to yieldGain),
                semanticLabel = "economic_harvest",
                economicReward = coinsGain.toDouble(),
                growthReward = xpGain.toDouble(),
                correlationId = corrId
            )
            batch.commit().await()
            Result.success("$yieldGain ${crop.labelFa}، +$coinsGain سکه و +$scoreGain امتیاز دریافت کردید.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun helpNeighborPlot(
        village: Village,
        user: UserProfile,
        plot: Plot
    ): Result<Unit> {
        if (plot.ownerId == user.userId || plot.publicEmpty) {
            return Result.failure(IllegalStateException("این زمین متعلق به همسایه نیست."))
        }
        if (plot.parsedCrop == CropType.NONE || plot.watered) {
            return Result.failure(IllegalStateException("این مزرعه نیاز به آبیاری ندارد."))
        }
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        val path = "villages/${village.villageId}/plots/${plot.plotDocId}"
        return try {
            val rewardCoins = 12L
            val rewardScore = 6L
            val corrId = EconomyValidator.newCorrelationId()
            val idemKey = EconomyValidator.newIdempotencyKey("help_${plot.gridX}_${plot.gridY}")

            val batch = db.batch()
            batch.update(
                vDoc(village.villageId).collection("plots").document(plot.plotDocId),
                mapOf("watered" to true, "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "coins" to (user.coins + rewardCoins),
                    "score" to (user.score + rewardScore),
                    "xp" to (user.xp + 10L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                events.ledgerDocRef(village.villageId, idemKey),
                events.buildLedgerMap(
                    village.villageId, idemKey, uid, uid, "neighbor_help",
                    coinsDelta = rewardCoins, scoreDelta = rewardScore, budgetDelta = 0L,
                    reason = "آبیاری و کمک به مزرعه همسایه",
                    correlationId = corrId
                )
            )
            events.appendEventBundle(
                batch = batch,
                villageId = village.villageId,
                actorId = uid,
                actorRole = user.role,
                eventType = "neighbor.helped.v1",
                entityType = "plot",
                entityId = plot.plotDocId,
                action = "water_neighbor",
                actionParams = mapOf("targetUserId" to plot.ownerId, "crop" to plot.cropType),
                stateBefore = mapOf("watered" to false),
                stateAfter = mapOf("watered" to true),
                context = events.buildContextMap(village, user),
                rewards = mapOf("coins" to rewardCoins, "score" to rewardScore, "xp" to 10L),
                semanticLabel = "social_cooperation",
                economicReward = rewardCoins.toDouble(),
                socialReward = 25.0,
                correlationId = corrId
            )
            events.appendNotification(
                batch, village.villageId, plot.ownerId,
                title = "کمک همسایه",
                body = "${user.displayName} مزرعه ${plot.parsedCrop.labelFa} شما را آبیاری کرد (+۲۵٪ محصول).",
                category = "social"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun purchasePlot(
        village: Village,
        user: UserProfile,
        plot: Plot,
        allPlots: List<Plot>
    ): Result<Unit> {
        EconomyValidator.canPurchasePlot(plot, allPlots, user.coins).onFailure { return Result.failure(it) }
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        val path = "villages/${village.villageId}/plots/${plot.plotDocId}"
        return try {
            val corrId = EconomyValidator.newCorrelationId()
            val idemKey = EconomyValidator.newIdempotencyKey("buyplot_${plot.gridX}_${plot.gridY}")
            val batch = db.batch()
            batch.update(
                vDoc(village.villageId).collection("plots").document(plot.plotDocId),
                mapOf(
                    "ownerId" to uid,
                    "ownerName" to user.displayName,
                    "status" to "owned",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "coins" to (user.coins - plot.priceCoins),
                    "score" to (user.score + 15L),
                    "xp" to (user.xp + 20L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                vDoc(village.villageId),
                mapOf(
                    "budget" to (village.budget + plot.priceCoins),
                    "stateVersion" to (village.stateVersion + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                events.ledgerDocRef(village.villageId, idemKey),
                events.buildLedgerMap(
                    village.villageId, idemKey, uid, uid, "plot_purchase",
                    coinsDelta = -plot.priceCoins, scoreDelta = 15L, budgetDelta = plot.priceCoins,
                    reason = "خرید قطعه زمین (${plot.gridX},${plot.gridY})",
                    correlationId = corrId
                )
            )
            events.appendEventBundle(
                batch = batch,
                villageId = village.villageId,
                actorId = uid,
                actorRole = user.role,
                eventType = "plot.purchased.v1",
                entityType = "plot",
                entityId = plot.plotDocId,
                action = "purchase_plot",
                actionParams = mapOf("gridX" to plot.gridX, "gridY" to plot.gridY, "price" to plot.priceCoins),
                stateBefore = mapOf("status" to "empty_public", "coins" to user.coins),
                stateAfter = mapOf("status" to "owned", "coins" to (user.coins - plot.priceCoins)),
                context = events.buildContextMap(village, user),
                rewards = mapOf("score" to 15L, "xp" to 20L, "budget" to plot.priceCoins),
                cost = mapOf("coins" to plot.priceCoins),
                semanticLabel = "land_investment",
                economicReward = 10.0,
                growthReward = 22.0,
                correlationId = corrId
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun upgradeHouse(
        village: Village,
        user: UserProfile,
        plot: Plot
    ): Result<Unit> {
        val currentLevel = plot.houseLevel.coerceAtLeast(if (plot.ownerId == user.userId) 0L else 0L)
        val cost = EconomyValidator.canUpgradeHouse(currentLevel, user.coins).getOrElse { return Result.failure(it) }
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        val path = "villages/${village.villageId}/plots/${plot.plotDocId}"
        return try {
            val newLevel = currentLevel + 1L
            val corrId = EconomyValidator.newCorrelationId()
            val idemKey = EconomyValidator.newIdempotencyKey("upgrade_${plot.gridX}_${plot.gridY}_$newLevel")
            val batch = db.batch()
            batch.update(
                vDoc(village.villageId).collection("plots").document(plot.plotDocId),
                mapOf(
                    "houseLevel" to newLevel,
                    "landLevel" to (plot.landLevel + 1L).coerceAtMost(10L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "coins" to (user.coins - cost),
                    "houseLevel" to maxOf(user.houseLevel, newLevel),
                    "score" to (user.score + 25L),
                    "xp" to (user.xp + 30L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                vDoc(village.villageId),
                mapOf(
                    "budget" to (village.budget + (cost / 4L)),
                    "stateVersion" to (village.stateVersion + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                events.ledgerDocRef(village.villageId, idemKey),
                events.buildLedgerMap(
                    village.villageId, idemKey, uid, uid, "house_upgrade",
                    coinsDelta = -cost, scoreDelta = 25L, budgetDelta = cost / 4L,
                    reason = "ارتقای خانه در قطعه (${plot.gridX},${plot.gridY}) به سطح $newLevel",
                    correlationId = corrId
                )
            )
            events.appendEventBundle(
                batch = batch,
                villageId = village.villageId,
                actorId = uid,
                actorRole = user.role,
                eventType = "building.upgraded.v1",
                entityType = "building",
                entityId = plot.plotDocId,
                action = "upgrade_house",
                actionParams = mapOf("newLevel" to newLevel, "cost" to cost),
                stateBefore = mapOf("houseLevel" to currentLevel, "coins" to user.coins),
                stateAfter = mapOf("houseLevel" to newLevel, "coins" to (user.coins - cost)),
                context = events.buildContextMap(village, user),
                rewards = mapOf("score" to 25L, "xp" to 30L, "budget" to cost / 4L),
                cost = mapOf("coins" to cost),
                semanticLabel = "infrastructure_growth",
                economicReward = 5.0,
                growthReward = 35.0,
                correlationId = corrId
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun placeBuilding(
        village: Village,
        user: UserProfile,
        plot: Plot,
        building: com.example.data.model.BuildingType
    ): Result<Unit> {
        if (building == com.example.data.model.BuildingType.NONE) {
            return Result.failure(IllegalArgumentException("نوع ساختمان معتبر نیست."))
        }
        if (plot.ownerId != user.userId) {
            return Result.failure(IllegalStateException("فقط روی زمین‌های خودتان می‌توانید ساختمان بسازید."))
        }
        if (!plot.isEmptyBuildable) {
            return Result.failure(IllegalStateException("این زمین خالی نیست. ابتدا آن را خالی یا جابه‌جا کنید."))
        }
        if (user.coins < building.buildCost) {
            return Result.failure(IllegalStateException("برای ساخت ${building.labelFa} به ${building.buildCost} سکه نیاز است."))
        }
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        val path = "villages/${village.villageId}/plots/${plot.plotDocId}"
        return try {
            val taxAmount = ((building.buildCost * village.taxRate) / 100L).coerceAtLeast(1L)
            val corrId = EconomyValidator.newCorrelationId()
            val idemKey = EconomyValidator.newIdempotencyKey("build_${plot.gridX}_${plot.gridY}_${building.key}")
            val plotUpdates = mutableMapOf<String, Any>(
                "buildingType" to building.key,
                "buildingLevel" to 1L,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (building == com.example.data.model.BuildingType.HOUSE) {
                plotUpdates["houseLevel"] = (plot.houseLevel + 1L).coerceAtMost(20L)
            }
            val batch = db.batch()
            batch.update(vDoc(village.villageId).collection("plots").document(plot.plotDocId), plotUpdates)
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "coins" to (user.coins - building.buildCost),
                    "score" to (user.score + building.buildScore),
                    "xp" to (user.xp + building.buildXp),
                    "houseLevel" to if (building == com.example.data.model.BuildingType.HOUSE) maxOf(user.houseLevel, plot.houseLevel + 1L) else user.houseLevel,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                vDoc(village.villageId),
                mapOf(
                    "budget" to (village.budget + taxAmount),
                    "stateVersion" to (village.stateVersion + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                events.ledgerDocRef(village.villageId, idemKey),
                events.buildLedgerMap(
                    village.villageId, idemKey, uid, uid, "building_placed",
                    coinsDelta = -building.buildCost, scoreDelta = building.buildScore, budgetDelta = taxAmount,
                    reason = "ساخت ${building.labelFa} در قطعه (${plot.gridX},${plot.gridY})",
                    correlationId = corrId
                )
            )
            events.appendEventBundle(
                batch = batch,
                villageId = village.villageId,
                actorId = uid,
                actorRole = user.role,
                eventType = "building.placed.v1",
                entityType = "building",
                entityId = plot.plotDocId,
                action = "place_building",
                actionParams = mapOf("buildingType" to building.key, "gridX" to plot.gridX, "gridY" to plot.gridY),
                stateBefore = mapOf("buildingType" to plot.buildingType, "coins" to user.coins),
                stateAfter = mapOf("buildingType" to building.key, "buildingLevel" to 1L, "coins" to (user.coins - building.buildCost)),
                context = events.buildContextMap(village, user),
                rewards = mapOf("score" to building.buildScore, "xp" to building.buildXp, "budget" to taxAmount),
                cost = mapOf("coins" to building.buildCost),
                semanticLabel = "infrastructure_growth",
                economicReward = 8.0,
                growthReward = 26.0,
                correlationId = corrId
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun upgradeBuilding(
        village: Village,
        user: UserProfile,
        plot: Plot
    ): Result<Unit> {
        val building = plot.effectiveBuilding
        if (building == com.example.data.model.BuildingType.NONE) {
            return Result.failure(IllegalStateException("ساختمانی برای ارتقا روی این زمین وجود ندارد."))
        }
        if (building == com.example.data.model.BuildingType.HOUSE) {
            return upgradeHouse(village, user, plot)
        }
        if (plot.ownerId != user.userId) {
            return Result.failure(IllegalStateException("فقط ساختمان‌های خودتان را می‌توانید ارتقا دهید."))
        }
        val currentLevel = plot.effectiveBuildingLevel.coerceAtLeast(1L)
        if (currentLevel >= building.maxLevel) {
            return Result.failure(IllegalStateException("${building.labelFa} به حداکثر سطح رسیده است."))
        }
        val cost = building.upgradeCost(currentLevel)
        if (user.coins < cost) {
            return Result.failure(IllegalStateException("برای ارتقای ${building.labelFa} به سطح ${currentLevel + 1} به $cost سکه نیاز است."))
        }
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        val path = "villages/${village.villageId}/plots/${plot.plotDocId}"
        return try {
            val newLevel = currentLevel + 1L
            val taxAmount = (cost / 4L).coerceAtLeast(1L)
            val corrId = EconomyValidator.newCorrelationId()
            val idemKey = EconomyValidator.newIdempotencyKey("upb_${plot.gridX}_${plot.gridY}_$newLevel")
            val batch = db.batch()
            batch.update(
                vDoc(village.villageId).collection("plots").document(plot.plotDocId),
                mapOf(
                    "buildingType" to building.key,
                    "buildingLevel" to newLevel,
                    "landLevel" to (plot.landLevel + 1L).coerceAtMost(10L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "coins" to (user.coins - cost),
                    "score" to (user.score + 24L),
                    "xp" to (user.xp + 28L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                vDoc(village.villageId),
                mapOf(
                    "budget" to (village.budget + taxAmount),
                    "stateVersion" to (village.stateVersion + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                events.ledgerDocRef(village.villageId, idemKey),
                events.buildLedgerMap(
                    village.villageId, idemKey, uid, uid, "building_upgrade",
                    coinsDelta = -cost, scoreDelta = 24L, budgetDelta = taxAmount,
                    reason = "ارتقای ${building.labelFa} به سطح $newLevel",
                    correlationId = corrId
                )
            )
            events.appendEventBundle(
                batch = batch,
                villageId = village.villageId,
                actorId = uid,
                actorRole = user.role,
                eventType = "building.upgraded.v1",
                entityType = "building",
                entityId = plot.plotDocId,
                action = "upgrade_building",
                actionParams = mapOf("buildingType" to building.key, "newLevel" to newLevel, "cost" to cost),
                stateBefore = mapOf("buildingLevel" to currentLevel, "coins" to user.coins),
                stateAfter = mapOf("buildingLevel" to newLevel, "coins" to (user.coins - cost)),
                context = events.buildContextMap(village, user),
                rewards = mapOf("score" to 24L, "xp" to 28L, "budget" to taxAmount),
                cost = mapOf("coins" to cost),
                semanticLabel = "infrastructure_growth",
                economicReward = 6.0,
                growthReward = 30.0,
                correlationId = corrId
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun swapPlotContents(
        village: Village,
        user: UserProfile,
        source: Plot,
        target: Plot
    ): Result<Unit> {
        if (source.plotDocId == target.plotDocId) {
            return Result.failure(IllegalArgumentException("مبدأ و مقصد نمی‌توانند یکی باشند."))
        }
        if (source.ownerId != user.userId || target.ownerId != user.userId) {
            return Result.failure(IllegalStateException("جابه‌جایی فقط بین زمین‌های تحت مالکیت خودتان مجاز است."))
        }
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        val path = "villages/${village.villageId}/plots/${source.plotDocId}"
        return try {
            val corrId = EconomyValidator.newCorrelationId()
            val plotsCol = vDoc(village.villageId).collection("plots")
            val batch = db.batch()
            batch.update(
                plotsCol.document(source.plotDocId),
                mapOf(
                    "cropType" to target.cropType,
                    "plantedAtMs" to target.plantedAtMs,
                    "readyAtMs" to target.readyAtMs,
                    "watered" to target.watered,
                    "houseLevel" to target.houseLevel,
                    "landLevel" to target.landLevel,
                    "buildingType" to target.buildingType,
                    "buildingLevel" to target.buildingLevel,
                    "swappedWith" to target.plotDocId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                plotsCol.document(target.plotDocId),
                mapOf(
                    "cropType" to source.cropType,
                    "plantedAtMs" to source.plantedAtMs,
                    "readyAtMs" to source.readyAtMs,
                    "watered" to source.watered,
                    "houseLevel" to source.houseLevel,
                    "landLevel" to source.landLevel,
                    "buildingType" to source.buildingType,
                    "buildingLevel" to source.buildingLevel,
                    "swappedWith" to source.plotDocId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            events.appendEventBundle(
                batch = batch,
                villageId = village.villageId,
                actorId = uid,
                actorRole = user.role,
                eventType = "plot.moved.v1",
                entityType = "plot",
                entityId = source.plotDocId,
                action = "swap_plots",
                actionParams = mapOf("source" to source.plotDocId, "target" to target.plotDocId),
                stateBefore = mapOf("sourceBuilding" to source.effectiveBuilding.key, "targetBuilding" to target.effectiveBuilding.key),
                stateAfter = mapOf("sourceBuilding" to target.effectiveBuilding.key, "targetBuilding" to source.effectiveBuilding.key),
                context = events.buildContextMap(village, user),
                semanticLabel = "layout_arrangement",
                growthReward = 3.0,
                correlationId = corrId
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinEvent(village: Village, user: UserProfile, event: VillageEvent): Result<Unit> {
        if (user.coins < event.entryFee) return Result.failure(IllegalStateException("سکه کافی برای شرکت در رویداد ندارید."))
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        val entryId = "${event.id}_$uid"
        return try {
            val existing = vDoc(village.villageId).collection("eventEntries").document(entryId).get().await()
            if (existing.exists()) return Result.failure(IllegalStateException("قبلاً در این رویداد ثبت‌نام کرده‌اید."))
            val corrId = EconomyValidator.newCorrelationId()
            val idemKey = EconomyValidator.newIdempotencyKey("evtjoin_${event.id.take(10)}")
            val batch = db.batch()
            batch.set(
                vDoc(village.villageId).collection("eventEntries").document(entryId),
                mapOf(
                    "villageId" to village.villageId,
                    "eventId" to event.id,
                    "userId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                vDoc(village.villageId).collection("events").document(event.id),
                mapOf(
                    "participantCount" to (event.participantCount + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "coins" to (user.coins - event.entryFee),
                    "score" to (user.score + event.rewardScore),
                    "xp" to (user.xp + 15L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                events.ledgerDocRef(village.villageId, idemKey),
                events.buildLedgerMap(
                    village.villageId, idemKey, uid, uid, "event_entry",
                    coinsDelta = -event.entryFee, scoreDelta = event.rewardScore, budgetDelta = event.entryFee,
                    reason = "شرکت در رویداد: ${event.title}",
                    correlationId = corrId
                )
            )
            events.appendEventBundle(
                batch, village.villageId, uid, user.role,
                "event.joined.v1", "event", event.id, "join_event",
                mapOf("title" to event.title, "entryFee" to event.entryFee),
                mapOf("participantCount" to event.participantCount),
                mapOf("participantCount" to event.participantCount + 1L),
                events.buildContextMap(village, user),
                rewards = mapOf("score" to event.rewardScore, "xp" to 15L),
                cost = mapOf("coins" to event.entryFee),
                semanticLabel = "social_participation",
                socialReward = 20.0,
                correlationId = corrId
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "villages/${village.villageId}/eventEntries/$entryId")
            Result.failure(e)
        }
    }

    suspend fun buyLotteryTicket(village: Village, user: UserProfile, lottery: Lottery): Result<Unit> {
        if (lottery.status != "open") return Result.failure(IllegalStateException("قرعه‌کشی بسته شده است."))
        if (user.coins < lottery.ticketPrice) return Result.failure(IllegalStateException("سکه کافی برای خرید بلیت ندارید."))
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        val ticketId = "tkt_${lottery.id.take(10)}_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        return try {
            val corrId = EconomyValidator.newCorrelationId()
            val idemKey = EconomyValidator.newIdempotencyKey("tkt_${lottery.id.take(8)}")
            val batch = db.batch()
            batch.set(
                vDoc(village.villageId).collection("lotteryTickets").document(ticketId),
                mapOf(
                    "villageId" to village.villageId,
                    "lotteryId" to lottery.id,
                    "userId" to uid,
                    "userName" to user.displayName,
                    "ticketNumber" to (lottery.ticketCount + 1L),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                vDoc(village.villageId).collection("lotteries").document(lottery.id),
                mapOf(
                    "ticketCount" to (lottery.ticketCount + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "coins" to (user.coins - lottery.ticketPrice),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                vDoc(village.villageId),
                mapOf(
                    "budget" to (village.budget + lottery.ticketPrice),
                    "stateVersion" to (village.stateVersion + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                events.ledgerDocRef(village.villageId, idemKey),
                events.buildLedgerMap(
                    village.villageId, idemKey, uid, uid, "lottery_ticket",
                    coinsDelta = -lottery.ticketPrice, scoreDelta = 0L, budgetDelta = lottery.ticketPrice,
                    reason = "خرید بلیت قرعه‌کشی: ${lottery.title}",
                    correlationId = corrId
                )
            )
            events.appendEventBundle(
                batch, village.villageId, uid, user.role,
                "lottery.ticket_bought.v1", "lottery", lottery.id, "buy_ticket",
                mapOf("lotteryTitle" to lottery.title, "ticketPrice" to lottery.ticketPrice),
                mapOf("ticketCount" to lottery.ticketCount),
                mapOf("ticketCount" to lottery.ticketCount + 1L),
                events.buildContextMap(village, user),
                cost = mapOf("coins" to lottery.ticketPrice),
                semanticLabel = "risk_decision",
                economicReward = 2.0,
                socialReward = 5.0,
                correlationId = corrId
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "villages/${village.villageId}/lotteryTickets/$ticketId")
            Result.failure(e)
        }
    }

    suspend fun voteOnProposal(village: Village, user: UserProfile, proposal: Proposal, voteYes: Boolean): Result<Unit> {
        if (proposal.status != "open") return Result.failure(IllegalStateException("این رأی‌گیری پایان یافته است."))
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        val voteId = "${proposal.id}_$uid"
        return try {
            val existing = vDoc(village.villageId).collection("votes").document(voteId).get().await()
            if (existing.exists()) return Result.failure(IllegalStateException("شما قبلاً در این همه‌پرسی رأی داده‌اید."))
            val batch = db.batch()
            batch.set(
                vDoc(village.villageId).collection("votes").document(voteId),
                mapOf(
                    "villageId" to village.villageId,
                    "proposalId" to proposal.id,
                    "userId" to uid,
                    "choice" to if (voteYes) "yes" else "no",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                vDoc(village.villageId).collection("proposals").document(proposal.id),
                mapOf(
                    "votesYes" to (proposal.votesYes + if (voteYes) 1L else 0L),
                    "votesNo" to (proposal.votesNo + if (voteYes) 0L else 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            events.appendEventBundle(
                batch, village.villageId, uid, user.role,
                "proposal.voted.v1", "proposal", proposal.id,
                if (voteYes) "vote_yes" else "vote_no",
                mapOf("title" to proposal.title, "choice" to if (voteYes) "yes" else "no"),
                mapOf("votesYes" to proposal.votesYes, "votesNo" to proposal.votesNo),
                mapOf("votesYes" to (proposal.votesYes + if (voteYes) 1L else 0L), "votesNo" to (proposal.votesNo + if (voteYes) 0L else 1L)),
                events.buildContextMap(village, user),
                semanticLabel = "civic_vote",
                socialReward = 15.0
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "villages/${village.villageId}/votes/$voteId")
            Result.failure(e)
        }
    }

    suspend fun sendChatMessage(village: Village, user: UserProfile, text: String): Result<Unit> {
        val clean = text.trim()
        if (clean.isBlank() || clean.length > 400) {
            return Result.failure(IllegalArgumentException("متن پیام باید بین ۱ تا ۴۰۰ حرف باشد."))
        }
        if (user.accountStatus == "muted") {
            return Result.failure(IllegalStateException("حساب شما در وضعیت سکوت موقت است."))
        }
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(18)}"
        return try {
            val batch = db.batch()
            batch.set(
                vDoc(village.villageId).collection("chatMessages").document(msgId),
                mapOf(
                    "villageId" to village.villageId,
                    "senderId" to uid,
                    "senderName" to user.displayName.take(60),
                    "senderRole" to user.role,
                    "text" to clean,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            events.appendEventBundle(
                batch, village.villageId, uid, user.role,
                "chat.sent.v1", "chat", msgId, "send_chat",
                mapOf("length" to clean.length),
                emptyMap(),
                mapOf("messageSent" to true),
                events.buildContextMap(village, user),
                semanticLabel = "social_interaction",
                socialReward = 4.0
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "villages/${village.villageId}/chatMessages/$msgId")
            Result.failure(e)
        }
    }

    suspend fun submitCitizenRequest(
        village: Village,
        user: UserProfile,
        requestType: String,
        description: String
    ): Result<Unit> {
        val clean = description.trim()
        if (clean.length < 4) return Result.failure(IllegalArgumentException("توضیحات درخواست حداقل ۴ حرف باشد."))
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        val reqId = "req_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        return try {
            val batch = db.batch()
            batch.set(
                vDoc(village.villageId).collection("requests").document(reqId),
                mapOf(
                    "villageId" to village.villageId,
                    "requesterId" to uid,
                    "requesterName" to user.displayName.take(60),
                    "requestType" to requestType,
                    "description" to clean.take(400),
                    "status" to "pending",
                    "reviewNote" to "",
                    "reviewedBy" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            events.appendEventBundle(
                batch, village.villageId, uid, user.role,
                "request.submitted.v1", "request", reqId, "submit_request",
                mapOf("requestType" to requestType),
                emptyMap(),
                mapOf("status" to "pending"),
                events.buildContextMap(village, user),
                semanticLabel = "civic_request",
                socialReward = 5.0
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "villages/${village.villageId}/requests/$reqId")
            Result.failure(e)
        }
    }

    suspend fun appealPunishment(
        village: Village,
        user: UserProfile,
        punishment: Punishment,
        appealText: String
    ): Result<Unit> {
        val clean = appealText.trim()
        if (clean.length < 3) return Result.failure(IllegalArgumentException("متن اعتراض را وارد کنید."))
        val uid = requireUid()
        return try {
            val batch = db.batch()
            batch.update(
                vDoc(village.villageId).collection("punishments").document(punishment.id),
                mapOf(
                    "appealText" to clean.take(400),
                    "status" to "appealed",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            events.appendEventBundle(
                batch, village.villageId, uid, user.role,
                "punishment.appealed.v1", "punishment", punishment.id, "appeal",
                mapOf("punishmentType" to punishment.punishmentType),
                mapOf("status" to punishment.status),
                mapOf("status" to "appealed"),
                events.buildContextMap(village, user),
                semanticLabel = "governance_appeal",
                socialReward = 2.0
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "villages/${village.villageId}/punishments/${punishment.id}")
            Result.failure(e)
        }
    }
}
