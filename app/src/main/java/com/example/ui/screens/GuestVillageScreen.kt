package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.data.model.FarmCatalog
import com.example.data.model.FarmDefaults
import com.example.data.model.FarmField
import com.example.data.model.FarmItem
import com.example.data.model.MachineQueueItem
import com.example.data.model.RoadsideListing
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.model.VillageNotification
import com.example.ui.state.FeedbackBanner
import java.util.UUID

private const val GUEST_UID = "guest_local"
private const val GUEST_VILLAGE_ID = "guest_village_local"
private const val DEMO_NEIGHBOR_1 = "demo_n1"
private const val DEMO_NEIGHBOR_2 = "demo_n2"

/**
 * Offline local sandbox running the exact same full-screen Hay Day landscape farm
 * plus two demo neighbors so guests can test visiting, watering, liking, and trading.
 * Never calls signInAnonymously() and never reads or writes Firestore.
 */
@Composable
fun GuestVillageScreen(
    onExitToAuth: () -> Unit
) {
    BackHandler { onExitToAuth() }

    val now0 = remember { System.currentTimeMillis() }

    var guestUser by remember {
        mutableStateOf(
            UserProfile(
                id = GUEST_UID,
                userId = GUEST_UID,
                displayName = "مهمان شهریار",
                role = UserRole.CITIZEN.key,
                villageId = GUEST_VILLAGE_ID,
                coins = 460L,
                score = 15L,
                xp = 15L,
                energy = 100L,
                houseLevel = 1L
            )
        )
    }

    var myFarm by remember {
        mutableStateOf(FarmDefaults.starterFarm(GUEST_UID, "مهمان شهریار", GUEST_VILLAGE_ID, now0))
    }

    var neighbor1 by remember {
        val base = FarmDefaults.starterFarm(DEMO_NEIGHBOR_1, "سارا باغدار", GUEST_VILLAGE_ID, now0)
        val fields = base.fields.mapIndexed { idx, f ->
            when (idx) {
                0, 1, 2 -> FarmField(f.id, f.gridCol, f.gridRow, FarmItem.SAFFRON.key, now0 - 5000L, now0 + 55_000L)
                4, 5 -> FarmField(f.id, f.gridCol, f.gridRow, FarmItem.POMEGRANATE.key, now0 - 8000L, now0 + 48_000L)
                else -> f
            }
        }
        mutableStateOf(base.withUpdates(fields = fields, likes = 14L).copy(farmLevel = 4L))
    }

    var neighbor2 by remember {
        val base = FarmDefaults.starterFarm(DEMO_NEIGHBOR_2, "امیر نانوا", GUEST_VILLAGE_ID, now0)
        val fields = base.fields.mapIndexed { idx, f ->
            if (idx in 0..3) FarmField(f.id, f.gridCol, f.gridRow, FarmItem.OLIVE.key, now0 - 6000L, now0 + 52_000L) else f
        }
        mutableStateOf(base.withUpdates(fields = fields, likes = 9L).copy(farmLevel = 3L))
    }

    var listings by remember {
        mutableStateOf(
            listOf(
                RoadsideListing(
                    id = "demo_ls1",
                    villageId = GUEST_VILLAGE_ID,
                    sellerId = DEMO_NEIGHBOR_1,
                    sellerName = "سارا باغدار",
                    itemKey = FarmItem.SAFFRON.key,
                    quantity = 2L,
                    priceCoins = 75L,
                    status = "open"
                ),
                RoadsideListing(
                    id = "demo_ls2",
                    villageId = GUEST_VILLAGE_ID,
                    sellerId = DEMO_NEIGHBOR_2,
                    sellerName = "امیر نانوا",
                    itemKey = FarmItem.BREAD.key,
                    quantity = 2L,
                    priceCoins = 68L,
                    status = "open"
                )
            )
        )
    }

    var visitingId by remember { mutableStateOf<String?>(null) }
    var truckSeq by remember { mutableIntStateOf(0) }
    var feedback by remember { mutableStateOf<FeedbackBanner?>(null) }

    val notifications = remember {
        listOf(
            VillageNotification(
                id = "guest_info",
                villageId = GUEST_VILLAGE_ID,
                recipientId = GUEST_UID,
                title = "حالت مهمان آفلاین",
                body = "همه امکانات مزرعه و بازدید از مزرعه همسایه‌های نمونه فعال است. برای بازی آنلاین با بازیکنان واقعی، با گوگل وارد شوید."
            )
        )
    }

    HayDayFarmScreen(
        user = guestUser,
        myFarm = myFarm,
        allFarms = listOf(myFarm, neighbor1, neighbor2),
        visitingFarmerId = visitingId,
        roadsideListings = listings,
        notifications = notifications,
        feedback = feedback,
        truckDispatchSeq = truckSeq,
        isGuest = true,
        onDismissFeedback = { feedback = null },
        onPlantBatch = { ids, crop ->
            val now = System.currentTimeMillis()
            val targets = myFarm.fields.filter { it.id in ids && it.isEmpty }
            val cost = crop.seedCost * targets.size
            if (targets.isEmpty()) return@HayDayFarmScreen
            if (guestUser.coins < cost) {
                feedback = FeedbackBanner("سکه کافی نیست ($cost سکه).", true)
            } else {
                val targetSet = targets.map { it.id }.toSet()
                myFarm = myFarm.withUpdates(
                    fields = myFarm.fields.map {
                        if (it.id in targetSet) it.copy(cropKey = crop.key, plantedAtMs = now, readyAtMs = now + crop.growDurationMs) else it
                    },
                    xpDelta = 3L * targets.size
                )
                guestUser = guestUser.copy(coins = guestUser.coins - cost, xp = guestUser.xp + 3L * targets.size)
                feedback = FeedbackBanner("${targets.size} زمین ${crop.labelFa} کاشته شد!", false)
            }
        },
        onHarvestBatch = { ids ->
            val now = System.currentTimeMillis()
            val targets = myFarm.fields.filter { it.id in ids && it.isReady(now) }
            if (targets.isEmpty()) return@HayDayFarmScreen
            val inv = myFarm.inventory.toMutableMap()
            var xpGain = 0L
            val targetSet = targets.map { it.id }.toSet()
            targets.forEach { f ->
                val c = f.crop ?: return@forEach
                inv[c.key] = (inv[c.key] ?: 0L) + if (f.watered) 3L else 2L
                xpGain += c.xpReward
            }
            myFarm = myFarm.withUpdates(
                inventory = inv,
                fields = myFarm.fields.map {
                    if (it.id in targetSet) it.copy(cropKey = "none", plantedAtMs = 0L, readyAtMs = 0L, watered = false) else it
                },
                xpDelta = xpGain
            )
            guestUser = guestUser.copy(score = guestUser.score + 3L * targets.size, xp = guestUser.xp + xpGain)
            feedback = FeedbackBanner("${targets.size} زمین برداشت شد (+$xpGain XP)!", false)
        },
        onPenClick = { pen ->
            val now = System.currentTimeMillis()
            val inv = myFarm.inventory.toMutableMap()
            when (pen.effectiveStatus(now)) {
                "ready" -> {
                    val prod = pen.kind.productItem
                    inv[prod.key] = (inv[prod.key] ?: 0L) + pen.kind.productYield
                    myFarm = myFarm.withUpdates(
                        inventory = inv,
                        pens = myFarm.pens.map { if (it.id == pen.id) it.copy(status = "hungry", readyAtMs = 0L) else it },
                        xpDelta = prod.xpReward
                    )
                    guestUser = guestUser.copy(score = guestUser.score + 5L, xp = guestUser.xp + prod.xpReward)
                    feedback = FeedbackBanner("${pen.kind.productYield} ${prod.labelFa} جمع‌آوری شد!", false)
                }
                "hungry" -> {
                    val feed = pen.kind.feedItem
                    val have = myFarm.countOf(feed)
                    if (have < 1L) {
                        feedback = FeedbackBanner("${feed.labelFa} ندارید — از آسیاب بسازید.", true)
                    } else {
                        inv[feed.key] = have - 1L
                        myFarm = myFarm.withUpdates(
                            inventory = inv,
                            pens = myFarm.pens.map { if (it.id == pen.id) it.copy(status = "producing", readyAtMs = now + pen.kind.produceDurationMs) else it },
                            xpDelta = 4L
                        )
                        feedback = FeedbackBanner("به ${pen.kind.labelFa} غذا داده شد!", false)
                    }
                }
                else -> feedback = FeedbackBanner("${pen.kind.labelFa} در حال تولید است...", false)
            }
        },
        onQueueRecipe = { rec ->
            if (rec.inputs.any { (i, q) -> myFarm.countOf(i) < q }) {
                feedback = FeedbackBanner("مواد اولیه کافی نیست.", true)
            } else {
                val inv = myFarm.inventory.toMutableMap()
                rec.inputs.forEach { (i, q) -> inv[i.key] = (inv[i.key] ?: 0L) - q }
                val now = System.currentTimeMillis()
                myFarm = myFarm.withUpdates(
                    inventory = inv,
                    machines = myFarm.machines.map { m ->
                        if (m.kind == rec.machine) {
                            val start = maxOf(now, m.queue.maxOfOrNull { it.readyAtMs } ?: now)
                            m.copy(queue = m.queue + MachineQueueItem(rec.id, start, start + rec.durationMs))
                        } else m
                    },
                    xpDelta = 3L
                )
                feedback = FeedbackBanner("${rec.labelFa} در صف تولید قرار گرفت!", false)
            }
        },
        onCollectMachineReady = { kind ->
            val now = System.currentTimeMillis()
            val m = myFarm.machines.firstOrNull { it.kind == kind } ?: return@HayDayFarmScreen
            val (ready, left) = m.queue.partition { it.isReady(now) }
            if (ready.isEmpty()) return@HayDayFarmScreen
            val inv = myFarm.inventory.toMutableMap()
            var xpGain = 0L
            ready.forEach { qi ->
                val r = FarmCatalog.recipeById(qi.recipeId) ?: return@forEach
                inv[r.output.key] = (inv[r.output.key] ?: 0L) + r.outputQty
                xpGain += r.xp
            }
            myFarm = myFarm.withUpdates(
                inventory = inv,
                machines = myFarm.machines.map { if (it.kind == kind) it.copy(queue = left) else it },
                xpDelta = xpGain
            )
            guestUser = guestUser.copy(score = guestUser.score + 6L * ready.size, xp = guestUser.xp + xpGain)
            feedback = FeedbackBanner("${ready.size} محصول از ${kind.labelFa} برداشته شد!", false)
        },
        onDeliverOrder = { order ->
            val item = order.item ?: return@HayDayFarmScreen
            val have = myFarm.countOf(item)
            if (have < order.quantity) {
                feedback = FeedbackBanner("موجودی ${item.labelFa} کافی نیست.", true)
            } else {
                val inv = myFarm.inventory.toMutableMap()
                inv[item.key] = have - order.quantity
                val repl = FarmDefaults.randomOrder(System.currentTimeMillis())
                myFarm = myFarm.withUpdates(
                    inventory = inv,
                    orders = myFarm.orders.map { if (it.id == order.id) repl else it },
                    xpDelta = order.xpReward
                )
                guestUser = guestUser.copy(coins = guestUser.coins + order.coinReward, score = guestUser.score + 15L, xp = guestUser.xp + order.xpReward)
                truckSeq += 1
                feedback = FeedbackBanner("کامیون ارسال شد (+${order.coinReward} سکه)!", false)
            }
        },
        onWaterNeighborField = { fieldId ->
            val target = visitingId ?: return@HayDayFarmScreen
            when (target) {
                DEMO_NEIGHBOR_1 -> neighbor1 = neighbor1.withUpdates(
                    fields = neighbor1.fields.map { if (it.id == fieldId) it.copy(watered = true) else it }
                )
                DEMO_NEIGHBOR_2 -> neighbor2 = neighbor2.withUpdates(
                    fields = neighbor2.fields.map { if (it.id == fieldId) it.copy(watered = true) else it }
                )
            }
            guestUser = guestUser.copy(coins = guestUser.coins + 15L, score = guestUser.score + 8L, xp = guestUser.xp + 10L)
            feedback = FeedbackBanner("زمین همسایه آبیاری شد (+۱۵ سکه و +۱۰ XP)!", false)
        },
        onLikeNeighbor = {
            when (visitingId) {
                DEMO_NEIGHBOR_1 -> neighbor1 = neighbor1.copy(likes = neighbor1.likes + 1L)
                DEMO_NEIGHBOR_2 -> neighbor2 = neighbor2.copy(likes = neighbor2.likes + 1L)
            }
            feedback = FeedbackBanner("مزرعه همسایه لایک شد!", false)
        },
        onCreateListing = { item, qty, price ->
            val have = myFarm.countOf(item)
            if (have < qty) {
                feedback = FeedbackBanner("موجودی کافی نیست.", true)
            } else {
                val inv = myFarm.inventory.toMutableMap()
                inv[item.key] = have - qty
                myFarm = myFarm.withUpdates(inventory = inv)
                listings = listOf(
                    RoadsideListing(
                        id = "gl_${UUID.randomUUID().toString().take(8)}",
                        villageId = GUEST_VILLAGE_ID,
                        sellerId = GUEST_UID,
                        sellerName = "مهمان شهریار",
                        itemKey = item.key,
                        quantity = qty,
                        priceCoins = price,
                        status = "open"
                    )
                ) + listings
                feedback = FeedbackBanner("کالا در غرفه فروش قرار گرفت!", false)
            }
        },
        onBuyListing = { ls ->
            val item = ls.item ?: return@HayDayFarmScreen
            if (guestUser.coins < ls.priceCoins) {
                feedback = FeedbackBanner("سکه کافی نیست.", true)
            } else {
                val inv = myFarm.inventory.toMutableMap()
                inv[item.key] = (inv[item.key] ?: 0L) + ls.quantity
                myFarm = myFarm.withUpdates(inventory = inv, xpDelta = 5L)
                guestUser = guestUser.copy(coins = guestUser.coins - ls.priceCoins, score = guestUser.score + 5L)
                listings = listings.map { if (it.id == ls.id) it.copy(status = "sold") else it }
                feedback = FeedbackBanner("${ls.quantity}× ${item.labelFa} خریداری شد!", false)
            }
        },
        onVisitNeighbor = { id -> visitingId = id },
        onReturnHome = { visitingId = null },
        onExitGuest = onExitToAuth
    )
}
