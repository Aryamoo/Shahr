package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.random.Random

enum class FarmItem(
    val key: String,
    val labelFa: String,
    val isSilo: Boolean,
    val basePrice: Long,
    val xpReward: Long,
    val growDurationMs: Long = 0L,
    val seedCost: Long = 0L
) {
    // Silo crops
    WHEAT("wheat", "گندم", true, 14L, 5L, 18_000L, 4L),
    SAFFRON("saffron", "زعفران", true, 48L, 14L, 38_000L, 15L),
    OLIVE("olive", "زیتون", true, 30L, 9L, 28_000L, 9L),
    POMEGRANATE("pomegranate", "انار", true, 38L, 11L, 34_000L, 12L),

    // Barn feeds & animal products & artisan goods
    FEED_CHICKEN("feed_chicken", "دانه مرغ", false, 10L, 3L),
    FEED_COW("feed_cow", "خوراک گاو", false, 16L, 4L),
    FEED_SHEEP("feed_sheep", "علوفه گوسفند", false, 18L, 5L),
    FLOUR("flour", "آرد سنگک", false, 24L, 7L),
    BREAD("bread", "نان تنوری", false, 44L, 12L),
    SAFFRON_CAKE("saffron_cake", "کلوچه زعفرانی", false, 92L, 22L),
    EGG("egg", "تخم‌مرغ", false, 22L, 6L),
    MILK("milk", "شیر تازه", false, 34L, 8L),
    CHEESE("cheese", "پنیر محلی", false, 68L, 16L),
    WOOL("wool", "پشم سفید", false, 42L, 10L);

    companion object {
        val crops: List<FarmItem> = listOf(WHEAT, SAFFRON, OLIVE, POMEGRANATE)
        val sellable: List<FarmItem> = entries.toList()
        fun fromKey(raw: String?): FarmItem? = entries.firstOrNull { it.key == raw }
    }
}

enum class AnimalKind(
    val key: String,
    val labelFa: String,
    val feedItem: FarmItem,
    val productItem: FarmItem,
    val produceDurationMs: Long,
    val productYield: Long
) {
    CHICKEN("chicken", "مرغدانی", FarmItem.FEED_CHICKEN, FarmItem.EGG, 24_000L, 2L),
    COW("cow", "آغل گاو", FarmItem.FEED_COW, FarmItem.MILK, 38_000L, 2L),
    SHEEP("sheep", "گله گوسفند", FarmItem.FEED_SHEEP, FarmItem.WOOL, 46_000L, 2L);

    companion object {
        fun fromKey(raw: String?): AnimalKind = entries.firstOrNull { it.key == raw } ?: CHICKEN
    }
}

enum class MachineKind(val key: String, val labelFa: String) {
    MILL("mill", "آسیاب و خوراک‌ساز"),
    BAKERY("bakery", "نانوایی تنوری"),
    DAIRY("dairy", "کارگاه لبنیات");

    companion object {
        fun fromKey(raw: String?): MachineKind = entries.firstOrNull { it.key == raw } ?: BAKERY
    }
}

data class ProductionRecipe(
    val id: String,
    val machine: MachineKind,
    val labelFa: String,
    val inputs: Map<FarmItem, Long>,
    val output: FarmItem,
    val outputQty: Long,
    val durationMs: Long,
    val xp: Long
)

object FarmCatalog {
    val recipes: List<ProductionRecipe> = listOf(
        ProductionRecipe("rec_flour", MachineKind.MILL, "آرد سنگک", mapOf(FarmItem.WHEAT to 2L), FarmItem.FLOUR, 1L, 18_000L, 8L),
        ProductionRecipe("rec_feed_chicken", MachineKind.MILL, "دانه مرغ", mapOf(FarmItem.WHEAT to 1L), FarmItem.FEED_CHICKEN, 2L, 14_000L, 5L),
        ProductionRecipe("rec_feed_cow", MachineKind.MILL, "خوراک گاو", mapOf(FarmItem.WHEAT to 2L), FarmItem.FEED_COW, 2L, 18_000L, 6L),
        ProductionRecipe("rec_feed_sheep", MachineKind.MILL, "علوفه گوسفند", mapOf(FarmItem.WHEAT to 2L, FarmItem.OLIVE to 1L), FarmItem.FEED_SHEEP, 2L, 20_000L, 7L),
        ProductionRecipe("rec_bread", MachineKind.BAKERY, "نان تنوری", mapOf(FarmItem.FLOUR to 1L), FarmItem.BREAD, 1L, 22_000L, 14L),
        ProductionRecipe("rec_saffron_cake", MachineKind.BAKERY, "کلوچه زعفرانی", mapOf(FarmItem.FLOUR to 1L, FarmItem.SAFFRON to 1L, FarmItem.EGG to 1L), FarmItem.SAFFRON_CAKE, 1L, 35_000L, 26L),
        ProductionRecipe("rec_cheese", MachineKind.DAIRY, "پنیر محلی", mapOf(FarmItem.MILK to 2L), FarmItem.CHEESE, 1L, 28_000L, 18L)
    )

    fun recipesFor(kind: MachineKind): List<ProductionRecipe> = recipes.filter { it.machine == kind }
    fun recipeById(id: String): ProductionRecipe? = recipes.firstOrNull { it.id == id }
}

data class FarmField(
    val id: String,
    val gridCol: Int,
    val gridRow: Int,
    val cropKey: String = "none",
    val plantedAtMs: Long = 0L,
    val readyAtMs: Long = 0L,
    val watered: Boolean = false,
    val wateredBy: String = ""
) {
    val crop: FarmItem? get() = FarmItem.fromKey(cropKey)
    val isEmpty: Boolean get() = crop == null
    fun isReady(nowMs: Long = System.currentTimeMillis()): Boolean = crop != null && nowMs >= readyAtMs
    fun progress(nowMs: Long = System.currentTimeMillis()): Float {
        if (crop == null || readyAtMs <= plantedAtMs) return 0f
        return ((nowMs - plantedAtMs).toFloat() / (readyAtMs - plantedAtMs).toFloat()).coerceIn(0f, 1f)
    }

    fun toMap(): Map<String, Any> = mapOf(
        "id" to id,
        "gridCol" to gridCol.toLong(),
        "gridRow" to gridRow.toLong(),
        "cropKey" to cropKey,
        "plantedAtMs" to plantedAtMs,
        "readyAtMs" to readyAtMs,
        "watered" to watered,
        "wateredBy" to wateredBy
    )

    companion object {
        fun fromMap(m: Map<*, *>): FarmField = FarmField(
            id = (m["id"] as? String).orEmpty(),
            gridCol = (m["gridCol"] as? Number)?.toInt() ?: 0,
            gridRow = (m["gridRow"] as? Number)?.toInt() ?: 0,
            cropKey = (m["cropKey"] as? String) ?: "none",
            plantedAtMs = (m["plantedAtMs"] as? Number)?.toLong() ?: 0L,
            readyAtMs = (m["readyAtMs"] as? Number)?.toLong() ?: 0L,
            watered = (m["watered"] as? Boolean) ?: false,
            wateredBy = (m["wateredBy"] as? String).orEmpty()
        )
    }
}

data class AnimalPen(
    val id: String,
    val kind: AnimalKind,
    val count: Int = 2,
    val status: String = "hungry", // hungry | producing | ready
    val readyAtMs: Long = 0L
) {
    fun effectiveStatus(nowMs: Long = System.currentTimeMillis()): String =
        if (status == "producing" && nowMs >= readyAtMs) "ready" else status

    fun toMap(): Map<String, Any> = mapOf(
        "id" to id,
        "kind" to kind.key,
        "count" to count.toLong(),
        "status" to status,
        "readyAtMs" to readyAtMs
    )

    companion object {
        fun fromMap(m: Map<*, *>): AnimalPen = AnimalPen(
            id = (m["id"] as? String).orEmpty(),
            kind = AnimalKind.fromKey(m["kind"] as? String),
            count = (m["count"] as? Number)?.toInt() ?: 2,
            status = (m["status"] as? String) ?: "hungry",
            readyAtMs = (m["readyAtMs"] as? Number)?.toLong() ?: 0L
        )
    }
}

data class MachineQueueItem(
    val recipeId: String,
    val startedAtMs: Long,
    val readyAtMs: Long
) {
    fun isReady(nowMs: Long = System.currentTimeMillis()): Boolean = nowMs >= readyAtMs
    fun progress(nowMs: Long = System.currentTimeMillis()): Float {
        if (readyAtMs <= startedAtMs) return 1f
        return ((nowMs - startedAtMs).toFloat() / (readyAtMs - startedAtMs).toFloat()).coerceIn(0f, 1f)
    }
    fun toMap(): Map<String, Any> = mapOf(
        "recipeId" to recipeId,
        "startedAtMs" to startedAtMs,
        "readyAtMs" to readyAtMs
    )
    companion object {
        fun fromMap(m: Map<*, *>): MachineQueueItem = MachineQueueItem(
            recipeId = (m["recipeId"] as? String).orEmpty(),
            startedAtMs = (m["startedAtMs"] as? Number)?.toLong() ?: 0L,
            readyAtMs = (m["readyAtMs"] as? Number)?.toLong() ?: 0L
        )
    }
}

data class ProductionMachine(
    val id: String,
    val kind: MachineKind,
    val queue: List<MachineQueueItem> = emptyList()
) {
    fun readyCount(nowMs: Long = System.currentTimeMillis()): Int = queue.count { it.isReady(nowMs) }
    fun activeItem(nowMs: Long = System.currentTimeMillis()): MachineQueueItem? = queue.firstOrNull { !it.isReady(nowMs) }
    fun toMap(): Map<String, Any> = mapOf(
        "id" to id,
        "kind" to kind.key,
        "queue" to queue.map { it.toMap() }
    )
    companion object {
        fun fromMap(m: Map<*, *>): ProductionMachine {
            val rawQ = (m["queue"] as? List<*>) ?: emptyList<Any>()
            return ProductionMachine(
                id = (m["id"] as? String).orEmpty(),
                kind = MachineKind.fromKey(m["kind"] as? String),
                queue = rawQ.mapNotNull { (it as? Map<*, *>)?.let(MachineQueueItem::fromMap) }
            )
        }
    }
}

data class TruckOrder(
    val id: String,
    val customerName: String,
    val itemKey: String,
    val quantity: Long,
    val coinReward: Long,
    val xpReward: Long
) {
    val item: FarmItem? get() = FarmItem.fromKey(itemKey)
    fun toMap(): Map<String, Any> = mapOf(
        "id" to id,
        "customerName" to customerName,
        "itemKey" to itemKey,
        "quantity" to quantity,
        "coinReward" to coinReward,
        "xpReward" to xpReward
    )
    companion object {
        fun fromMap(m: Map<*, *>): TruckOrder = TruckOrder(
            id = (m["id"] as? String).orEmpty(),
            customerName = (m["customerName"] as? String) ?: "مشتری",
            itemKey = (m["itemKey"] as? String) ?: FarmItem.WHEAT.key,
            quantity = (m["quantity"] as? Number)?.toLong() ?: 2L,
            coinReward = (m["coinReward"] as? Number)?.toLong() ?: 40L,
            xpReward = (m["xpReward"] as? Number)?.toLong() ?: 15L
        )
    }
}

@Keep
@IgnoreExtraProperties
data class FarmState(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val villageId: String = "",
    val farmLevel: Long = 1L,
    val xp: Long = 0L,
    val siloCapacity: Long = 50L,
    val barnCapacity: Long = 50L,
    val inventory: Map<String, Long> = emptyMap(),
    val fieldsRaw: List<Map<String, Any>> = emptyList(),
    val pensRaw: List<Map<String, Any>> = emptyList(),
    val machinesRaw: List<Map<String, Any>> = emptyList(),
    val ordersRaw: List<Map<String, Any>> = emptyList(),
    val likes: Long = 0L,
    val lastActiveMs: Long = 0L,
    val truckReturnAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val fields: List<FarmField> get() = fieldsRaw.map(FarmField::fromMap)
    val pens: List<AnimalPen> get() = pensRaw.map(AnimalPen::fromMap)
    val machines: List<ProductionMachine> get() = machinesRaw.map(ProductionMachine::fromMap)
    val orders: List<TruckOrder> get() = ordersRaw.map(TruckOrder::fromMap)

    fun countOf(item: FarmItem): Long = inventory[item.key] ?: 0L
    val siloUsed: Long get() = FarmItem.entries.filter { it.isSilo }.sumOf { countOf(it) }
    val barnUsed: Long get() = FarmItem.entries.filter { !it.isSilo }.sumOf { countOf(it) }
    val xpForNextLevel: Long get() = 60L * farmLevel
    val isOnline: Boolean get() = (System.currentTimeMillis() - lastActiveMs) < 180_000L
    val needsHelpCount: Int
        get() = fields.count { !it.isEmpty && !it.watered && !it.isReady() }

    fun withUpdates(
        inventory: Map<String, Long> = this.inventory,
        fields: List<FarmField>? = null,
        pens: List<AnimalPen>? = null,
        machines: List<ProductionMachine>? = null,
        orders: List<TruckOrder>? = null,
        xpDelta: Long = 0L,
        likes: Long = this.likes,
        truckReturnAtMs: Long = this.truckReturnAtMs
    ): FarmState {
        var newXp = this.xp + xpDelta
        var newLevel = this.farmLevel
        while (newXp >= 60L * newLevel && newLevel < 100L) {
            newXp -= 60L * newLevel
            newLevel += 1L
        }
        return copy(
            inventory = inventory,
            fieldsRaw = fields?.map { it.toMap() } ?: fieldsRaw,
            pensRaw = pens?.map { it.toMap() } ?: pensRaw,
            machinesRaw = machines?.map { it.toMap() } ?: machinesRaw,
            ordersRaw = orders?.map { it.toMap() } ?: ordersRaw,
            xp = newXp,
            farmLevel = newLevel,
            likes = likes,
            lastActiveMs = System.currentTimeMillis(),
            truckReturnAtMs = truckReturnAtMs
        )
    }

    fun toFirestoreMap(includeCreatedAt: Boolean = false): Map<String, Any> {
        val m = mutableMapOf<String, Any>(
            "ownerId" to ownerId,
            "ownerName" to ownerName.take(60),
            "villageId" to villageId,
            "farmLevel" to farmLevel,
            "xp" to xp,
            "siloCapacity" to siloCapacity,
            "barnCapacity" to barnCapacity,
            "inventory" to inventory,
            "fieldsRaw" to fieldsRaw,
            "pensRaw" to pensRaw,
            "machinesRaw" to machinesRaw,
            "ordersRaw" to ordersRaw,
            "likes" to likes,
            "lastActiveMs" to lastActiveMs,
            "truckReturnAtMs" to truckReturnAtMs,
            "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
        )
        if (includeCreatedAt) {
            m["createdAt"] = com.google.firebase.firestore.FieldValue.serverTimestamp()
        }
        return m
    }
}

@Keep
@IgnoreExtraProperties
data class RoadsideListing(
    @DocumentId val id: String = "",
    val villageId: String = "",
    val sellerId: String = "",
    val sellerName: String = "",
    val itemKey: String = "",
    val quantity: Long = 1L,
    val priceCoins: Long = 20L,
    val status: String = "open", // open | sold
    val buyerId: String = "",
    val buyerName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val item: FarmItem? get() = FarmItem.fromKey(itemKey)
}

object FarmDefaults {
    private val customers = listOf("نانوایی محله", "باغ‌دار زاگرس", "حجره بازار", "کافه فیروزه", "کاروانسرا")

    fun randomOrder(seed: Long = System.currentTimeMillis()): TruckOrder {
        val pool = listOf(
            FarmItem.WHEAT to 3L,
            FarmItem.SAFFRON to 2L,
            FarmItem.OLIVE to 2L,
            FarmItem.POMEGRANATE to 2L,
            FarmItem.EGG to 2L,
            FarmItem.MILK to 2L,
            FarmItem.BREAD to 1L,
            FarmItem.FLOUR to 2L,
            FarmItem.CHEESE to 1L,
            FarmItem.WOOL to 2L
        )
        val rng = Random(seed)
        val (item, qty) = pool[rng.nextInt(pool.size)]
        val cust = customers[rng.nextInt(customers.size)]
        return TruckOrder(
            id = "ord_${seed % 1_000_000}_${rng.nextInt(999)}",
            customerName = cust,
            itemKey = item.key,
            quantity = qty,
            coinReward = item.basePrice * qty + 14L,
            xpReward = item.xpReward * qty + 10L
        )
    }

    fun starterFarm(ownerId: String, ownerName: String, villageId: String, nowMs: Long = System.currentTimeMillis()): FarmState {
        val starterFields = buildList {
            for (r in 0 until 3) {
                for (c in 0 until 4) {
                    val idx = r * 4 + c
                    val f = when {
                        idx in 0..2 -> FarmField(
                            id = "f_${c}_${r}",
                            gridCol = c,
                            gridRow = r,
                            cropKey = FarmItem.WHEAT.key,
                            plantedAtMs = nowMs - 25_000L,
                            readyAtMs = nowMs - 1_000L // ready to swipe-harvest right away!
                        )
                        idx == 3 -> FarmField(
                            id = "f_${c}_${r}",
                            gridCol = c,
                            gridRow = r,
                            cropKey = FarmItem.SAFFRON.key,
                            plantedAtMs = nowMs - 5_000L,
                            readyAtMs = nowMs + 28_000L
                        )
                        else -> FarmField(id = "f_${c}_${r}", gridCol = c, gridRow = r)
                    }
                    add(f)
                }
            }
        }
        val starterPens = listOf(
            AnimalPen("pen_chicken", AnimalKind.CHICKEN, count = 3, status = "ready", readyAtMs = nowMs - 1000L),
            AnimalPen("pen_cow", AnimalKind.COW, count = 2, status = "hungry"),
            AnimalPen("pen_sheep", AnimalKind.SHEEP, count = 2, status = "hungry")
        )
        val starterMachines = listOf(
            ProductionMachine("m_mill", MachineKind.MILL),
            ProductionMachine("m_bakery", MachineKind.BAKERY),
            ProductionMachine("m_dairy", MachineKind.DAIRY)
        )
        val starterOrders = listOf(
            TruckOrder("ord_1", "نانوایی محله", FarmItem.WHEAT.key, 3L, 58L, 18L),
            TruckOrder("ord_2", "کافه فیروزه", FarmItem.EGG.key, 2L, 62L, 20L),
            TruckOrder("ord_3", "حجره بازار", FarmItem.BREAD.key, 1L, 72L, 24L)
        )
        val starterInv = mapOf(
            FarmItem.WHEAT.key to 6L,
            FarmItem.SAFFRON.key to 2L,
            FarmItem.OLIVE.key to 2L,
            FarmItem.POMEGRANATE.key to 2L,
            FarmItem.FLOUR.key to 2L,
            FarmItem.FEED_CHICKEN.key to 3L,
            FarmItem.FEED_COW.key to 2L,
            FarmItem.FEED_SHEEP.key to 2L
        )
        return FarmState(
            id = ownerId,
            ownerId = ownerId,
            ownerName = ownerName,
            villageId = villageId,
            farmLevel = 1L,
            xp = 15L,
            siloCapacity = 50L,
            barnCapacity = 50L,
            inventory = starterInv,
            fieldsRaw = starterFields.map { it.toMap() },
            pensRaw = starterPens.map { it.toMap() },
            machinesRaw = starterMachines.map { it.toMap() },
            ordersRaw = starterOrders.map { it.toMap() },
            likes = 0L,
            lastActiveMs = nowMs
        )
    }
}
