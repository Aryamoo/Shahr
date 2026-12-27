package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.BuildingType
import com.example.data.model.CropType
import com.example.data.model.Plot
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.model.Village
import com.example.data.model.VillageBiome
import com.example.data.model.VillageNotification
import com.example.data.model.VillageSeason
import com.example.data.model.VillageWeather
import com.example.domain.EconomyValidator
import com.example.ui.components.FeedbackToastCard
import com.example.ui.state.FeedbackBanner
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.TurquoisePrimary

private const val GUEST_UID = "guest_local"
private const val NEIGHBOR_UID = "neighbor_local"
private const val GUEST_VILLAGE_ID = "guest_village_local"

/**
 * Offline local sandbox village for Guest Mode.
 * Never calls signInAnonymously() and never reads or writes Firestore.
 */
@Composable
fun GuestVillageScreen(
    onExitToAuth: () -> Unit
) {
    BackHandler { onExitToAuth() }

    var guestUser by remember {
        mutableStateOf(
            UserProfile(
                id = GUEST_UID,
                userId = GUEST_UID,
                displayName = "مهمان شهریار",
                role = UserRole.CITIZEN.key,
                villageId = GUEST_VILLAGE_ID,
                coins = 420L,
                score = 10L,
                xp = 0L,
                energy = 100L,
                houseLevel = 1L
            )
        )
    }

    var guestVillage by remember {
        mutableStateOf(
            Village(
                id = GUEST_VILLAGE_ID,
                villageId = GUEST_VILLAGE_ID,
                name = "روستای آزمایشی شهریار",
                code = "GUEST0",
                leaderId = NEIGHBOR_UID,
                biome = VillageBiome.ZAGROS.key,
                season = VillageSeason.SPRING.key,
                weather = VillageWeather.SUNNY.key,
                budget = 1500L,
                publicPlotQuota = 6L,
                publicPlotsAllocated = 3L,
                taxRate = 5L,
                memberCount = 2L
            )
        )
    }

    var plots by remember {
        mutableStateOf(
            buildList {
                for (y in 0L until 4L) {
                    for (x in 0L until 4L) {
                        val id = "plot_${x}_${y}"
                        val plot = when {
                            x == 0L && y == 0L -> Plot(
                                id = id,
                                villageId = GUEST_VILLAGE_ID,
                                gridX = x,
                                gridY = y,
                                ownerId = GUEST_UID,
                                ownerName = "مهمان شهریار",
                                status = "owned",
                                houseLevel = 1L,
                                buildingType = BuildingType.HOUSE.key,
                                buildingLevel = 1L,
                                priceCoins = 100L
                            )
                            x == 0L && y == 1L -> Plot(
                                id = id,
                                villageId = GUEST_VILLAGE_ID,
                                gridX = x,
                                gridY = y,
                                ownerId = GUEST_UID,
                                ownerName = "مهمان شهریار",
                                status = "owned",
                                priceCoins = 115L
                            )
                            x == 1L && y == 0L -> Plot(
                                id = id,
                                villageId = GUEST_VILLAGE_ID,
                                gridX = x,
                                gridY = y,
                                ownerId = NEIGHBOR_UID,
                                ownerName = "همسایه باغدار",
                                status = "owned",
                                cropType = CropType.WHEAT.key,
                                plantedAtMs = System.currentTimeMillis() - 10_000L,
                                readyAtMs = System.currentTimeMillis() + 60_000L,
                                watered = false,
                                priceCoins = 115L
                            )
                            else -> Plot(
                                id = id,
                                villageId = GUEST_VILLAGE_ID,
                                gridX = x,
                                gridY = y,
                                status = "empty_public",
                                priceCoins = 100L + (x + y) * 15L
                            )
                        }
                        add(plot)
                    }
                }
            }
        )
    }

    val notifications = remember {
        listOf(
            VillageNotification(
                id = "guest_n1",
                villageId = GUEST_VILLAGE_ID,
                recipientId = GUEST_UID,
                title = "خوش آمدید به حالت مهمان آفلاین",
                body = "می‌توانید خرید زمین، کاشت، برداشت، ارتقای خانه و کمک به همسایه را به‌صورت محلی امتحان کنید. برای ذخیره ابری و بازی آنلاین، با گوگل وارد شوید.",
                category = "welcome"
            )
        )
    }

    var feedback by remember { mutableStateOf<FeedbackBanner?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Surface(
            color = SaffronContainer,
            border = BorderStroke(1.dp, SaffronGold.copy(alpha = 0.35f)),
            shape = RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                androidx.compose.material3.Icon(
                    Icons.Rounded.CloudOff,
                    contentDescription = null,
                    tint = SaffronGold
                )
                Text(
                    text = "حالت مهمان (آفلاین روی دستگاه — بدون ذخیره ابری)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onExitToAuth,
                    modifier = Modifier.testTag("guest_exit_to_login_button")
                ) {
                    Text("ورود آنلاین", color = TurquoisePrimary, fontWeight = FontWeight.Bold)
                }
            }
        }

        AnimatedVisibility(visible = feedback != null) {
            feedback?.let { banner ->
                FeedbackToastCard(
                    banner = banner,
                    onDismiss = { feedback = null },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            VillageHomeScreen(
                user = guestUser,
                village = guestVillage,
                plots = plots,
                notifications = notifications,
                onPlant = { plot, crop ->
                    EconomyValidator.canPlant(crop, plot, guestUser.coins, guestUser.energy)
                        .onFailure { err -> feedback = FeedbackBanner(err.message ?: "خطا در کاشت", true) }
                        .onSuccess {
                            val now = System.currentTimeMillis()
                            guestUser = guestUser.copy(
                                coins = guestUser.coins - crop.seedCost,
                                energy = guestUser.energy - crop.energyCost,
                                xp = guestUser.xp + 5L
                            )
                            plots = plots.map {
                                if (it.id == plot.id) it.copy(
                                    cropType = crop.key,
                                    plantedAtMs = now,
                                    readyAtMs = now + crop.growDurationMs,
                                    watered = false
                                ) else it
                            }
                            feedback = FeedbackBanner("${crop.labelFa} در حالت مهمان کاشته شد.", false)
                        }
                },
                onHarvest = { plot ->
                    val crop = plot.parsedCrop
                    if (crop == CropType.NONE || !plot.readyForHarvest()) {
                        feedback = FeedbackBanner("محصول هنوز آماده برداشت نیست.", true)
                    } else {
                        guestUser = guestUser.copy(
                            coins = guestUser.coins + crop.harvestCoins,
                            score = guestUser.score + crop.harvestScore,
                            xp = guestUser.xp + crop.harvestXp,
                            wheat = guestUser.wheat + if (crop == CropType.WHEAT) crop.harvestYield else 0L,
                            saffron = guestUser.saffron + if (crop == CropType.SAFFRON) crop.harvestYield else 0L,
                            olive = guestUser.olive + if (crop == CropType.OLIVE) crop.harvestYield else 0L,
                            pomegranate = guestUser.pomegranate + if (crop == CropType.POMEGRANATE) crop.harvestYield else 0L
                        )
                        plots = plots.map {
                            if (it.id == plot.id) it.copy(
                                cropType = CropType.NONE.key,
                                plantedAtMs = 0L,
                                readyAtMs = 0L,
                                watered = false
                            ) else it
                        }
                        feedback = FeedbackBanner("+${crop.harvestCoins} سکه و +${crop.harvestScore} امتیاز برداشت شد.", false)
                    }
                },
                onHelpNeighbor = { plot ->
                    if (plot.watered) {
                        feedback = FeedbackBanner("این مزرعه قبلاً آبیاری شده است.", true)
                    } else {
                        guestUser = guestUser.copy(
                            coins = guestUser.coins + 12L,
                            score = guestUser.score + 10L,
                            xp = guestUser.xp + 8L,
                            energy = (guestUser.energy - 5L).coerceAtLeast(0L)
                        )
                        plots = plots.map {
                            if (it.id == plot.id) it.copy(watered = true) else it
                        }
                        feedback = FeedbackBanner("مزرعه همسایه آبیاری شد (+۱۲ سکه، +۱۰ امتیاز).", false)
                    }
                },
                onPurchasePlot = { plot ->
                    EconomyValidator.canPurchasePlot(plot, plots, guestUser.coins)
                        .onFailure { err -> feedback = FeedbackBanner(err.message ?: "خطا در خرید زمین", true) }
                        .onSuccess {
                            guestUser = guestUser.copy(
                                coins = guestUser.coins - plot.priceCoins,
                                score = guestUser.score + 12L,
                                xp = guestUser.xp + 15L
                            )
                            guestVillage = guestVillage.copy(budget = guestVillage.budget + plot.priceCoins)
                            plots = plots.map {
                                if (it.id == plot.id) it.copy(
                                    ownerId = GUEST_UID,
                                    ownerName = "مهمان شهریار",
                                    status = "owned"
                                ) else it
                            }
                            feedback = FeedbackBanner("قطعه زمین (${plot.gridX + 1}، ${plot.gridY + 1}) خریداری شد.", false)
                        }
                },
                onUpgradeHouse = {
                    EconomyValidator.canUpgradeHouse(guestUser.houseLevel, guestUser.coins)
                        .onFailure { err -> feedback = FeedbackBanner(err.message ?: "خطا در ارتقای خانه", true) }
                        .onSuccess { cost ->
                            val nextLevel = guestUser.houseLevel + 1L
                            guestUser = guestUser.copy(
                                coins = guestUser.coins - cost,
                                houseLevel = nextLevel,
                                score = guestUser.score + 20L,
                                xp = guestUser.xp + 25L
                            )
                            plots = plots.map {
                                if (it.ownerId == GUEST_UID && it.houseLevel > 0L) {
                                    it.copy(houseLevel = nextLevel, buildingLevel = if (it.parsedBuilding == BuildingType.HOUSE) nextLevel else it.buildingLevel)
                                } else it
                            }
                            feedback = FeedbackBanner("خانه به سطح $nextLevel ارتقا یافت.", false)
                        }
                },
                onPlaceBuilding = { plot, building ->
                    when {
                        building == BuildingType.NONE ->
                            feedback = FeedbackBanner("نوع ساختمان معتبر نیست.", true)
                        plot.ownerId != GUEST_UID ->
                            feedback = FeedbackBanner("فقط روی زمین‌های خودتان می‌توانید ساختمان بسازید.", true)
                        !plot.isEmptyBuildable ->
                            feedback = FeedbackBanner("این زمین خالی نیست.", true)
                        guestUser.coins < building.buildCost ->
                            feedback = FeedbackBanner("برای ساخت ${building.labelFa} به ${building.buildCost} سکه نیاز است.", true)
                        else -> {
                            guestUser = guestUser.copy(
                                coins = guestUser.coins - building.buildCost,
                                score = guestUser.score + building.buildScore,
                                xp = guestUser.xp + building.buildXp,
                                houseLevel = if (building == BuildingType.HOUSE) maxOf(guestUser.houseLevel, plot.houseLevel + 1L) else guestUser.houseLevel
                            )
                            plots = plots.map {
                                if (it.id == plot.id) it.copy(
                                    buildingType = building.key,
                                    buildingLevel = 1L,
                                    houseLevel = if (building == BuildingType.HOUSE) (it.houseLevel + 1L).coerceAtMost(20L) else it.houseLevel
                                ) else it
                            }
                            feedback = FeedbackBanner("${building.labelFa} در حالت مهمان ساخته شد.", false)
                        }
                    }
                },
                onUpgradeBuilding = { plot ->
                    val building = plot.effectiveBuilding
                    val currentLevel = plot.effectiveBuildingLevel.coerceAtLeast(1L)
                    val cost = building.upgradeCost(currentLevel)
                    when {
                        building == BuildingType.NONE ->
                            feedback = FeedbackBanner("ساختمانی برای ارتقا وجود ندارد.", true)
                        plot.ownerId != GUEST_UID ->
                            feedback = FeedbackBanner("فقط ساختمان‌های خودتان قابل ارتقا هستند.", true)
                        currentLevel >= building.maxLevel ->
                            feedback = FeedbackBanner("${building.labelFa} به حداکثر سطح رسیده است.", true)
                        guestUser.coins < cost ->
                            feedback = FeedbackBanner("سکه کافی برای ارتقای ${building.labelFa} ندارید ($cost سکه).", true)
                        else -> {
                            val nextLevel = currentLevel + 1L
                            guestUser = guestUser.copy(
                                coins = guestUser.coins - cost,
                                score = guestUser.score + 24L,
                                xp = guestUser.xp + 28L
                            )
                            plots = plots.map {
                                if (it.id == plot.id) it.copy(
                                    buildingType = building.key,
                                    buildingLevel = nextLevel,
                                    landLevel = (it.landLevel + 1L).coerceAtMost(10L)
                                ) else it
                            }
                            feedback = FeedbackBanner("${building.labelFa} به سطح $nextLevel ارتقا یافت.", false)
                        }
                    }
                },
                onSwapPlots = { source, target ->
                    if (source.plotDocId == target.plotDocId) {
                        feedback = FeedbackBanner("مبدأ و مقصد یکی هستند.", true)
                    } else if (source.ownerId != GUEST_UID || target.ownerId != GUEST_UID) {
                        feedback = FeedbackBanner("جابه‌جایی فقط بین زمین‌های خودتان مجاز است.", true)
                    } else {
                        plots = plots.map { p ->
                            when (p.plotDocId) {
                                source.plotDocId -> p.copy(
                                    cropType = target.cropType,
                                    plantedAtMs = target.plantedAtMs,
                                    readyAtMs = target.readyAtMs,
                                    watered = target.watered,
                                    houseLevel = target.houseLevel,
                                    landLevel = target.landLevel,
                                    buildingType = target.buildingType,
                                    buildingLevel = target.buildingLevel,
                                    swappedWith = target.plotDocId
                                )
                                target.plotDocId -> p.copy(
                                    cropType = source.cropType,
                                    plantedAtMs = source.plantedAtMs,
                                    readyAtMs = source.readyAtMs,
                                    watered = source.watered,
                                    houseLevel = source.houseLevel,
                                    landLevel = source.landLevel,
                                    buildingType = source.buildingType,
                                    buildingLevel = source.buildingLevel,
                                    swappedWith = source.plotDocId
                                )
                                else -> p
                            }
                        }
                        feedback = FeedbackBanner("مکان ساختمان و مزرعه در حالت مهمان جابه‌جا شد.", false)
                    }
                }
            )
        }
    }
}
