package com.example.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.example.R
import com.example.data.model.AnimalKind
import com.example.data.model.FarmField
import com.example.data.model.MachineKind

data class HayDaySpriteAtlas(
    val meadow: ImageBitmap,
    val farmhouse: ImageBitmap,
    val barn: ImageBitmap,
    val silo: ImageBitmap,
    val mill: ImageBitmap,
    val bakery: ImageBitmap,
    val dairy: ImageBitmap,
    val shop: ImageBitmap,
    val truck: ImageBitmap,
    val orderBoard: ImageBitmap,
    val chicken: ImageBitmap,
    val cow: ImageBitmap,
    val sheep: ImageBitmap
) {
    fun spriteForMachine(kind: MachineKind): ImageBitmap = when (kind) {
        MachineKind.MILL -> mill
        MachineKind.BAKERY -> bakery
        MachineKind.DAIRY -> dairy
    }

    fun spriteForAnimal(kind: AnimalKind): ImageBitmap = when (kind) {
        AnimalKind.CHICKEN -> chicken
        AnimalKind.COW -> cow
        AnimalKind.SHEEP -> sheep
    }
}

private fun decodeBitmap(context: Context, resId: Int, sampleSize: Int = 1): ImageBitmap {
    val opts = BitmapFactory.Options().apply {
        inScaled = false
        inSampleSize = sampleSize
    }
    return BitmapFactory.decodeResource(context.resources, resId, opts).asImageBitmap()
}

@Composable
fun rememberHayDaySprites(): HayDaySpriteAtlas {
    val context = LocalContext.current
    return remember(context) {
        HayDaySpriteAtlas(
            meadow = decodeBitmap(context, R.drawable.img_hayday_meadow),
            farmhouse = decodeBitmap(context, R.drawable.img_sprite_farmhouse),
            barn = decodeBitmap(context, R.drawable.img_sprite_barn),
            silo = decodeBitmap(context, R.drawable.img_sprite_silo),
            mill = decodeBitmap(context, R.drawable.img_sprite_mill),
            bakery = decodeBitmap(context, R.drawable.img_sprite_bakery),
            dairy = decodeBitmap(context, R.drawable.img_sprite_dairy),
            shop = decodeBitmap(context, R.drawable.img_sprite_shop),
            truck = decodeBitmap(context, R.drawable.img_sprite_truck),
            orderBoard = decodeBitmap(context, R.drawable.img_sprite_orderboard),
            chicken = decodeBitmap(context, R.drawable.img_sprite_chicken),
            cow = decodeBitmap(context, R.drawable.img_sprite_cow),
            sheep = decodeBitmap(context, R.drawable.img_sprite_sheep)
        )
    }
}

enum class FarmInteractiveKind {
    FARMHOUSE, BARN, SILO, MILL, BAKERY, DAIRY, ORDER_BOARD, TRUCK, SHOP
}

data class FarmBuildingSpot(
    val kind: FarmInteractiveKind,
    val rect: Rect,
    val labelFa: String
)

data class AnimalPenSpot(
    val kind: AnimalKind,
    val rect: Rect,
    val labelFa: String
)

object FarmWorldLayout {
    const val WORLD_W = 1600f
    const val WORLD_H = 900f

    const val FIELD_COLS = 4
    const val FIELD_ROWS = 3
    private const val FIELDS_ORIGIN_X = 515f
    private const val FIELDS_ORIGIN_Y = 358f
    private const val FIELD_W = 104f
    private const val FIELD_H = 54f
    private const val FIELD_GAP_X = 12f
    private const val FIELD_GAP_Y = 10f
    private const val FIELD_SHEAR_X = -16f // Cozy gentle perspective slant

    val buildings: List<FarmBuildingSpot> = listOf(
        FarmBuildingSpot(FarmInteractiveKind.FARMHOUSE, Rect(575f, 138f, 755f, 342f), "عمارت"),
        FarmBuildingSpot(FarmInteractiveKind.BARN, Rect(775f, 160f, 965f, 340f), "انبار"),
        FarmBuildingSpot(FarmInteractiveKind.SILO, Rect(970f, 136f, 1068f, 322f), "سیلو"),
        FarmBuildingSpot(FarmInteractiveKind.MILL, Rect(1082f, 178f, 1236f, 366f), "آسیاب"),
        FarmBuildingSpot(FarmInteractiveKind.BAKERY, Rect(1224f, 286f, 1392f, 464f), "نانوایی"),
        FarmBuildingSpot(FarmInteractiveKind.DAIRY, Rect(1042f, 372f, 1208f, 546f), "لبنیات"),
        FarmBuildingSpot(FarmInteractiveKind.ORDER_BOARD, Rect(884f, 536f, 986f, 678f), "سفارش‌ها"),
        FarmBuildingSpot(FarmInteractiveKind.SHOP, Rect(1168f, 526f, 1348f, 726f), "غرفه فروش")
    )

    val truckParkRect = Rect(956f, 646f, 1134f, 790f)

    val animalPens: List<AnimalPenSpot> = listOf(
        AnimalPenSpot(AnimalKind.CHICKEN, Rect(256f, 366f, 444f, 474f), "مرغدانی"),
        AnimalPenSpot(AnimalKind.COW, Rect(236f, 492f, 460f, 608f), "آغل گاو"),
        AnimalPenSpot(AnimalKind.SHEEP, Rect(522f, 558f, 738f, 660f), "گله گوسفند")
    )

    fun fieldRect(col: Int, row: Int): Rect {
        val left = FIELDS_ORIGIN_X + col * (FIELD_W + FIELD_GAP_X) + row * FIELD_SHEAR_X
        val top = FIELDS_ORIGIN_Y + row * (FIELD_H + FIELD_GAP_Y)
        return Rect(left, top, left + FIELD_W, top + FIELD_H)
    }

    fun fieldCenter(col: Int, row: Int): Offset = fieldRect(col, row).center

    fun findFieldAt(worldPt: Offset, fields: List<FarmField>): FarmField? {
        return fields.firstOrNull { f ->
            val r = fieldRect(f.gridCol, f.gridRow).inflate(6f)
            r.contains(worldPt)
        }
    }

    fun findPenAt(worldPt: Offset): AnimalPenSpot? =
        animalPens.firstOrNull { it.rect.inflate(10f).contains(worldPt) }

    fun findBuildingAt(worldPt: Offset, truckOffsetX: Float): FarmBuildingSpot? {
        val movedTruck = truckParkRect.translate(truckOffsetX, roadYOffset(truckParkRect.center.x + truckOffsetX))
        if (movedTruck.inflate(12f).contains(worldPt) && truckOffsetX in -120f..120f) {
            return FarmBuildingSpot(FarmInteractiveKind.TRUCK, movedTruck, "کامیون")
        }
        return buildings.asReversed().firstOrNull { it.rect.inflate(8f).contains(worldPt) }
    }

    /** Gentle follow along the painted golden dirt road curve. */
    fun roadYOffset(worldX: Float): Float {
        return when {
            worldX < 750f -> ((750f - worldX) * 0.06f).coerceAtMost(42f)
            worldX > 1100f -> -((worldX - 1100f) * 0.16f).coerceAtMost(110f)
            else -> 0f
        }
    }
}
