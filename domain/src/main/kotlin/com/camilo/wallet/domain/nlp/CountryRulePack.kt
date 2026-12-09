package com.camilo.wallet.domain.nlp

import com.camilo.wallet.core.money.CurrencyCode
import kotlinx.serialization.Serializable

@Serializable
data class CountryRulePack(
    val countryCode: String,
    val countryName: String,
    val defaultCurrency: CurrencyCode,
    val noisePatterns: List<String> = emptyList(),
    val declinePatterns: List<String> = emptyList(),
    val reversalPatterns: List<String> = emptyList(),
    val cardPaymentPatterns: List<String> = emptyList(),
    val transferOutPatterns: List<String> = emptyList(),
    val incomePatterns: List<String> = emptyList(),
    val expensePatterns: List<String> = emptyList(),
    val institutions: List<InstitutionNlpSpec> = emptyList()
)

@Serializable
data class InstitutionNlpSpec(
    val institutionKey: String,
    val displayName: String,
    val knownPackages: List<String> = emptyList(),
    val textSignatures: List<String> = emptyList(),
    val merchantPatterns: List<String> = emptyList(),
    val accountDigitsPatterns: List<String> = emptyList()
)

object BuiltInRulePacks {

    val COLOMBIA = CountryRulePack(
        countryCode = "CO",
        countryName = "Colombia",
        defaultCurrency = CurrencyCode.COP,
        noisePatterns = listOf(
            "clave dinamica",
            "codigo de seguridad",
            "codigo de verificacion",
            "tu codigo es",
            "otp",
            "iniciaste sesion",
            "ingreso exitoso a tu sucursal",
            "intento de ingreso",
            "extracto disponible",
            "tu extracto ya esta listo",
            "aprovecha hasta",
            "solicita tu tarjeta",
            "preaprobado",
            "califica nuestra atencion"
        ),
        declinePatterns = listOf(
            "compra rechazada",
            "transaccion rechazada",
            "pago rechazado",
            "fue rechazada",
            "fue declinada",
            "compra declinada",
            "fondos insuficientes",
            "saldo insuficiente",
            "cupo insuficiente",
            "no fue aprobada",
            "tarjeta bloqueada"
        ),
        reversalPatterns = listOf(
            "compra reversada",
            "transaccion reversada",
            "reverso de compra",
            "reverso exitoso",
            "reversion de compra",
            "anulacion de compra",
            "compra anulada",
            "reembolso aprobado",
            "reembolso por",
            "devolucion de compra",
            "se reverso tu compra",
            "reversamos"
        ),
        cardPaymentPatterns = listOf(
            "recibimos el pago de tu tarjeta",
            "pago de tu tarjeta de credito",
            "abono a tu tarjeta de credito",
            "pagaste tu tarjeta",
            "pago exitoso de tarjeta"
        ),
        transferOutPatterns = listOf(
            "transferencia exitosa",
            "transferiste",
            "transferencia por",
            "transferencia a",
            "enviaste",
            "envio exitoso a",
            "recarga pse exitosa hacia"
        ),
        incomePatterns = listOf(
            "recibiste una transferencia",
            "recibiste",
            "te cayeron",
            "te enviaron",
            "abono por",
            "abono de nomina",
            "pago de nomina",
            "consignacion por",
            "deposito recibido",
            "rendimientos abonados",
            "ganaste cashback"
        ),
        expensePatterns = listOf(
            "compra aprobada",
            "compra exitosa",
            "compra por",
            "compra app",
            "compra .",
            "compra:",
            "aprobado(a)",
            "transaccion aprobada",
            "pagaste",
            "pago exitoso",
            "pago aprobado",
            "debitamos",
            "retiro exitoso",
            "retiro por",
            "sacaste",
            "consumo por",
            "cargo por",
            "cobro automatico"
        ),
        institutions = listOf(
            InstitutionNlpSpec(
                institutionKey = "bancolombia",
                displayName = "Bancolombia",
                knownPackages = listOf(
                    "com.todo1.mobile",
                    "co.com.bancolombia.personas.superapp"
                ),
                textSignatures = listOf("bancolombia", "bcolombia", "a la mano"),
                merchantPatterns = listOf(
                    """(?i)(?:en|a)\s+([A-Za-z0-9ÁÉÍÓÚÑáéíóúñ*._&/\-\s]{2,45}?)(?:\s+con\s+|\s+desde\s+|\s+el\s+\d|\s+a\s+las\s+|\s+hora\s+|\.\s*|\s+t\.?\s*cred|\s+t\.?\s*deb|\s+cta|\s+saldo|$)"""
                ),
                accountDigitsPatterns = listOf(
                    """(?i)(?:t\.?\s*cred|t\.?\s*deb|tdc|cta(?:\.\s*aho|\.\s*cte)?|cuenta|ahorros|corriente|prod(?:ucto)?|tarjeta)\s*(?:nro|no\.?|terminada\s+en)?\s*[*•xX]{0,4}\s*(\d{3,4})\b""",
                    """[*•]{1,4}\s*(\d{3,4})\b"""
                )
            ),
            InstitutionNlpSpec(
                institutionKey = "nequi",
                displayName = "Nequi",
                knownPackages = listOf("com.nequi.MobileApp"),
                textSignatures = listOf("nequi", "te cayeron"),
                merchantPatterns = listOf(
                    """(?i)(?:pagaste|enviaste|te cayeron|recibiste).*?(?:en|a|de)\s+([A-Za-z0-9ÁÉÍÓÚÑáéíóúñ*._&/\-\s]{2,45}?)(?:\.|!|\s+tu saldo|\s+ref|$)"""
                )
            ),
            InstitutionNlpSpec(
                institutionKey = "nu_co",
                displayName = "Nu Colombia",
                knownPackages = listOf("com.nu.production"),
                textSignatures = listOf("nu:", "tarjeta nu", "cuenta nu", "cajita", "moradita"),
                merchantPatterns = listOf(
                    """(?i)(?:en|a|de)\s+([A-Za-z0-9ÁÉÍÓÚÑáéíóúñ*._&/\-\s]{2,45}?)(?:\s+con\s+tu\s+tarjeta|\s+terminada\s+en|\s+[*•]+\d{3,4}|\.|$)"""
                ),
                accountDigitsPatterns = listOf(
                    """(?i)(?:terminada\s+en|tarjeta|cuenta|[*•]{1,4})\s*(\d{3,4})\b"""
                )
            ),
            InstitutionNlpSpec(
                institutionKey = "daviplata",
                displayName = "DaviPlata",
                knownPackages = listOf("com.davivienda.daviplataapp"),
                textSignatures = listOf("daviplata"),
                merchantPatterns = listOf(
                    """(?i)\b(?:lugar|establecimiento|comercio)\s*[:.]?\s*([A-Za-z0-9ÁÉÍÓÚÑáéíóúñ*._&/\-\s]{2,45}?)(?:\s+hora\b|\s+tarjeta\b|\s+el\s+\d|\.\s*$|\.$|$)""",
                    """(?i)(?:en|a|de)\s+([A-Za-z0-9ÁÉÍÓÚÑáéíóúñ*._&/\-\s]{2,45}?)(?:\s+con\s+|\s+el\s+\d|\.|$)"""
                )
            ),
            InstitutionNlpSpec(
                institutionKey = "davivienda",
                displayName = "Davivienda",
                knownPackages = listOf("com.davivienda.daviviendaapp"),
                textSignatures = listOf("davivienda"),
                merchantPatterns = listOf(
                    """(?i)\b(?:lugar|establecimiento|comercio)\s*[:.]?\s*([A-Za-z0-9ÁÉÍÓÚÑáéíóúñ*._&/\-\s]{2,45}?)(?:\s+hora\b|\s+tarjeta\b|\s+el\s+\d|\.\s*$|\.$|$)""",
                    """(?i)(?:en|a)\s+([A-Za-z0-9ÁÉÍÓÚÑáéíóúñ*._&/\-\s]{2,45}?)(?:\s+con\s+|\s+el\s+\d|\.|$)"""
                ),
                accountDigitsPatterns = listOf(
                    """(?i)(?:tdc|tdd|tarjeta|cta|cuenta|terminada\s+en|[*•]{1,4})\s*[*•]?\s*(\d{3,4})\b"""
                )
            ),
            InstitutionNlpSpec(
                institutionKey = "lulo",
                displayName = "Lulo Bank",
                knownPackages = listOf("com.lulobank.app"),
                textSignatures = listOf("lulo bank", "lulo:", "tu lulo"),
                merchantPatterns = listOf(
                    """(?i)(?:en|a|de)\s+([A-Za-z0-9ÁÉÍÓÚÑáéíóúñ*._&/\-\s]{2,45}?)(?:\s+con\s+|\.|$)"""
                ),
                accountDigitsPatterns = listOf(
                    """(?i)(?:terminada\s+en|tarjeta|cuenta|[*•]{1,4})\s*(\d{3,4})\b"""
                )
            ),
            InstitutionNlpSpec(
                institutionKey = "bbva_co",
                displayName = "BBVA",
                knownPackages = listOf("com.bbva.bbvacontigo", "co.com.bbva.mb"),
                textSignatures = listOf("bbva"),
                accountDigitsPatterns = listOf(
                    """(?i)(?:tarjeta|cta|cuenta|[*•]{1,4})\s*(\d{3,4})\b"""
                )
            )
        )
    )

    val GLOBAL_WALLETS = CountryRulePack(
        countryCode = "GLOBAL",
        countryName = "Global Wallets & International",
        defaultCurrency = CurrencyCode.USD,
        noisePatterns = listOf("verification code", "security code", "one-time password", "sign-in"),
        declinePatterns = listOf("declined", "was declined", "insufficient funds", "payment failed"),
        reversalPatterns = listOf("refunded", "refund from", "reversed", "reversal", "voided"),
        cardPaymentPatterns = listOf("credit card payment received"),
        transferOutPatterns = listOf("you sent", "transfer sent to"),
        incomePatterns = listOf("you received", "money added", "direct deposit"),
        expensePatterns = listOf("paid", "purchase at", "spent", "charged", "pagaste con"),
        institutions = listOf(
            InstitutionNlpSpec(
                institutionKey = "google_wallet",
                displayName = "Google Wallet",
                knownPackages = listOf(
                    "com.google.android.apps.walletnfcrel",
                    "com.google.android.gms"
                ),
                textSignatures = listOf("google wallet", "gpay", "google pay", "visa •", "mastercard •"),
                merchantPatterns = listOf(
                    """(?i)(?:en|at)\s+([A-Za-z0-9ÁÉÍÓÚÑáéíóúñ*._&/\-\s]{2,45}?)(?:\s+con\s+(?:visa|mastercard|amex)|\s+with\s+(?:visa|mastercard|amex)|\.|$)""",
                    """^([A-Za-z0-9ÁÉÍÓÚÑáéíóúñ*._&/\-\s]{2,40})$"""
                ),
                accountDigitsPatterns = listOf(
                    """(?i)(?:visa|mastercard|amex|tarjeta|card)?\s*[•*xX]{2,4}\s*(\d{3,4})\b"""
                )
            )
        )
    )

    val ALL_DEFAULT: List<CountryRulePack> = listOf(COLOMBIA, GLOBAL_WALLETS)
}
