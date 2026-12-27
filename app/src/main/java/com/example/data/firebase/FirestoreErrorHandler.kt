package com.example.data.firebase

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = try {
        FirebaseAuth.getInstance().currentUser
    } catch (_: Exception) {
        null
    }

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

fun friendlyPersianError(error: Throwable?): String {
    val root = generateSequence(error) { it.cause }
        .firstOrNull { it is FirebaseFirestoreException }
        ?: error
    val msg = root?.message.orEmpty()
    return when {
        msg.contains("PERMISSION_DENIED", ignoreCase = true) ->
            "دسترسی به این عملیات مجاز نیست. نقش یا شرایط زمین را بررسی کنید."
        msg.contains("UNAVAILABLE", ignoreCase = true) ->
            "ارتباط با سرور برقرار نشد. اینترنت خود را بررسی و دوباره تلاش کنید."
        msg.contains("ALREADY_EXISTS", ignoreCase = true) ->
            "این عملیات قبلاً ثبت شده است (کلید یکتاسازی)."
        msg.contains("Quota exceeded", ignoreCase = true) ->
            "سقف استفاده روزانه پایگاه‌داده پر شده است؛ فردا دوباره امتحان کنید."
        root?.localizedMessage?.isNotBlank() == true -> root.localizedMessage!!
        else -> "خطای غیرمنتظره‌ای رخ داد. لطفاً دوباره تلاش کنید."
    }
}
