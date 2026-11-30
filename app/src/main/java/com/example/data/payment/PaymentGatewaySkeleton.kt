package com.example.data.payment

/**
 * AligarAgroVet to'lov tizimi va 5% platforma komissiyasi arxitektura skeleti.
 *
 * Hozirgi bosqichda aktiv usullar:
 * - Admin orqali to'lash (telefon orqali kelishish)
 * - Qabul qilishda naqd pul
 * - Nasiya (0% foizsiz, Direktor tasdig'i bilan)
 *
 * Keyingi bosqich (Bank va to'lov tizimlari litsenziyasidan so'ng):
 * 1. Bankdan Merchant ID / Service ID va Secret Key olinadi.
 * 2. Server (PHP / Cloud Function) tarafda CreateInvoice + Webhook (Callback) imzosi tekshiriladi.
 * 3. Quyidagi [PaymentGatewaySkeleton] interfeysi Click / Payme / Uzcard-Humo SDK/WebView orqali ulanadi.
 */
object PlatformCommissionPolicy {
    const val PLATFORM_FEE_PERCENT: Long = 5L

    fun calculatePlatformFeeSum(amountSum: Long): Long {
        if (amountSum <= 0L) return 0L
        return (amountSum * PLATFORM_FEE_PERCENT) / 100L
    }

    fun calculateSellerNetSum(amountSum: Long): Long {
        return (amountSum - calculatePlatformFeeSum(amountSum)).coerceAtLeast(0L)
    }
}

enum class PaymentProviderType(
    val displayTitle: String,
    val isLiveNow: Boolean
) {
    ADMIN_PHONE("Admin orqali to'lash", true),
    CASH_ON_DELIVERY("Qabul qilishda naqd pul", true),
    NASIYA_ZERO_PERCENT("Nasiya (0% foizsiz)", true),
    CLICK_MERCHANT("Click (Bank ruxsatidan so'ng)", false),
    PAYME_MERCHANT("Payme (Bank ruxsatidan so'ng)", false),
    UZCARD_HUMO("Uzcard / Humo (Bank ruxsatidan so'ng)", false)
}

data class PaymentInitRequest(
    val orderNumber: String,
    val amountTiyin: Long,
    val provider: PaymentProviderType,
    val customerPhone: String
)

sealed interface PaymentInitResult {
    data class CheckoutUrl(val invoiceId: String, val redirectUrl: String) : PaymentInitResult
    data class OfflineAgreement(val message: String) : PaymentInitResult
    data class PendingBankLicense(val providerName: String) : PaymentInitResult
}

interface PaymentGatewaySkeleton {
    suspend fun initializePayment(request: PaymentInitRequest): PaymentInitResult
}

class DefaultPaymentGatewaySkeleton : PaymentGatewaySkeleton {
    override suspend fun initializePayment(request: PaymentInitRequest): PaymentInitResult {
        return when (request.provider) {
            PaymentProviderType.ADMIN_PHONE,
            PaymentProviderType.CASH_ON_DELIVERY,
            PaymentProviderType.NASIYA_ZERO_PERCENT -> PaymentInitResult.OfflineAgreement(
                message = "Buyurtma adminga yuborildi. Aloqa orqali tasdiqlanadi."
            )

            PaymentProviderType.CLICK_MERCHANT,
            PaymentProviderType.PAYME_MERCHANT,
            PaymentProviderType.UZCARD_HUMO -> PaymentInitResult.PendingBankLicense(
                providerName = request.provider.displayTitle
            )
        }
    }
}
