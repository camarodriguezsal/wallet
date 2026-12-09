package com.camilo.wallet.domain.model

object DefaultCatalog {

    const val CAT_GROCERIES = "cat_groceries"
    const val CAT_DINING = "cat_dining"
    const val CAT_TRANSPORT = "cat_transport"
    const val CAT_HOUSING_UTILITIES = "cat_utilities"
    const val CAT_SUBSCRIPTIONS = "cat_subscriptions"
    const val CAT_SHOPPING = "cat_shopping"
    const val CAT_HEALTH = "cat_health"
    const val CAT_ENTERTAINMENT = "cat_entertainment"
    const val CAT_TRAVEL = "cat_travel"
    const val CAT_FEES_TAXES = "cat_fees"
    const val CAT_OTHER_EXPENSE = "cat_other_expense"

    const val CAT_SALARY = "cat_salary"
    const val CAT_TRANSFERS_IN = "cat_freelance"
    const val CAT_INVESTMENTS = "cat_investments"
    const val CAT_OTHER_INCOME = "cat_other_income"

    const val ACCT_OTROS_ID = "acct_otros_unassigned"
    const val ACCT_CASH_COP_ID = "acct_cash_cop"
    const val GROUP_KEY_EFECTIVO = "standalone_efectivo"
    const val GROUP_KEY_OTROS = "standalone_otros"
    const val OTROS_COLOR_HEX = 0xFF607D8BL
    const val CASH_COLOR_HEX = 0xFF2E7D32L

    val categories: List<Category> = listOf(
        Category(
            id = CAT_GROCERIES,
            name = "Supermercado y Mercado",
            type = CategoryType.EXPENSE,
            iconKey = "shopping_cart",
            colorHex = 0xFF2E7D32L,
            seedKeywords = listOf(
                "exito", "carulla", "d1", "tiendas d1", "ara", "alkosto", "jumbo",
                "olimpica", "makro", "pricesmart", "merqueo", "surtimax", "fruver", "oxxo"
            )
        ),
        Category(
            id = CAT_DINING,
            name = "Restaurantes y Domicilios",
            type = CategoryType.EXPENSE,
            iconKey = "restaurant",
            colorHex = 0xFFE65100L,
            seedKeywords = listOf(
                "rappi", "crepes", "waffles", "juan valdez", "starbucks", "corral",
                "mcdonalds", "frisby", "kfc", "dominos", "pizza", "cafe", "restaurante",
                "panaderia", "uber eats", "didi food", "wok", "archies", "tostao"
            )
        ),
        Category(
            id = CAT_TRANSPORT,
            name = "Transporte y Gasolina",
            type = CategoryType.EXPENSE,
            iconKey = "directions_car",
            colorHex = 0xFF1565C0L,
            seedKeywords = listOf(
                "uber", "didi", "cabify", "indrive", "terpel", "primax", "texaco",
                "biomax", "eds", "flypass", "gopass", "peaje", "parqueadero", "metro",
                "transmilenio", "civica", "tullave", "taxi"
            )
        ),
        Category(
            id = CAT_HOUSING_UTILITIES,
            name = "Vivienda y Servicios",
            type = CategoryType.EXPENSE,
            iconKey = "home",
            colorHex = 0xFF00838FL,
            seedKeywords = listOf(
                "epm", "enel", "codensa", "vanti", "acueducto", "claro", "movistar",
                "tigo", "wom", "etb", "une", "arriendo", "administracion", "servicios"
            )
        ),
        Category(
            id = CAT_SUBSCRIPTIONS,
            name = "Suscripciones y Digital",
            type = CategoryType.EXPENSE,
            iconKey = "subscriptions",
            colorHex = 0xFF6A1B9AL,
            seedKeywords = listOf(
                "netflix", "spotify", "youtube", "google", "apple", "icloud", "disney",
                "hbo", "max", "prime video", "openai", "chatgpt", "claude", "github",
                "playstation", "xbox", "steam", "canva", "microsoft"
            )
        ),
        Category(
            id = CAT_SHOPPING,
            name = "Compras y Tiendas",
            type = CategoryType.EXPENSE,
            iconKey = "shopping_bag",
            colorHex = 0xFFAD1457L,
            seedKeywords = listOf(
                "amazon", "mercadolibre", "mercado libre", "falabella", "homecenter",
                "ktronix", "mac center", "ishop", "zara", "hm", "adidas", "nike",
                "decathlon", "arturo calle", "panamericana", "temu", "shein", "aliexpress"
            )
        ),
        Category(
            id = CAT_HEALTH,
            name = "Salud y Farmacia",
            type = CategoryType.EXPENSE,
            iconKey = "medical_services",
            colorHex = 0xFFC62828L,
            seedKeywords = listOf(
                "cruz verde", "farmatodo", "la rebaja", "pasteur", "cafam", "colsubsidio",
                "drogueria", "farmacia", "sura", "sanitas", "colsanitas", "clinica", "odontologia"
            )
        ),
        Category(
            id = CAT_ENTERTAINMENT,
            name = "Entretenimiento y Ocio",
            type = CategoryType.EXPENSE,
            iconKey = "movie",
            colorHex = 0xFF4527A0L,
            seedKeywords = listOf(
                "cine colombia", "cinemark", "procinal", "royal films", "tuboleta",
                "taquillalive", "eticket", "bar", "discoteca", "bolera"
            )
        ),
        Category(
            id = CAT_TRAVEL,
            name = "Viajes y Hoteles",
            type = CategoryType.EXPENSE,
            iconKey = "flight",
            colorHex = 0xFF0277BDL,
            seedKeywords = listOf(
                "avianca", "latam", "wingo", "copa", "airbnb", "booking", "despegar",
                "expedia", "hotel", "aeropuerto", "duty free"
            )
        ),
        Category(
            id = CAT_FEES_TAXES,
            name = "Impuestos y Comisiones",
            type = CategoryType.EXPENSE,
            iconKey = "account_balance",
            colorHex = 0xFF546E7AL,
            seedKeywords = listOf(
                "4x1000", "gmf", "cuota de manejo", "comision", "dian", "impuesto", "iva", "retiro cajero"
            )
        ),
        Category(
            id = CAT_OTHER_EXPENSE,
            name = "Otros Gastos",
            type = CategoryType.EXPENSE,
            iconKey = "receipt_long",
            colorHex = 0xFF78909CL
        ),
        Category(
            id = CAT_SALARY,
            name = "Nómina y Salario",
            type = CategoryType.INCOME,
            iconKey = "payments",
            colorHex = 0xFF1B5E20L,
            seedKeywords = listOf("nomina", "pago de nomina", "salario", "sueldo", "quincena")
        ),
        Category(
            id = CAT_TRANSFERS_IN,
            name = "Pagos Recibidos y Ventas",
            type = CategoryType.INCOME,
            iconKey = "call_received",
            colorHex = 0xFF00695CL,
            seedKeywords = listOf("te enviaron", "te cayeron", "recibiste", "abono", "consignacion", "honorarios")
        ),
        Category(
            id = CAT_INVESTMENTS,
            name = "Rendimientos e Intereses",
            type = CategoryType.INCOME,
            iconKey = "trending_up",
            colorHex = 0xFF2E7D32L,
            seedKeywords = listOf("rendimientos", "intereses", "cajita", "cdt", "dividendos", "cashback")
        ),
        Category(
            id = CAT_OTHER_INCOME,
            name = "Otros Ingresos",
            type = CategoryType.INCOME,
            iconKey = "add_card",
            colorHex = 0xFF388E3CL
        )
    )

    val defaultColombianInstitutions: List<FinancialInstitution> = listOf(
        FinancialInstitution(
            id = "inst_bancolombia",
            institutionKey = "bancolombia",
            name = "Bancolombia",
            countryCode = "CO",
            linkedPackageNames = listOf(
                "com.todo1.mobile",
                "co.com.bancolombia.personas.superapp"
            ),
            smsSenders = listOf("85594", "891333", "891602", "87400", "bancolombia"),
            routingMode = InstitutionRoutingMode.SUBACCOUNTS_WITH_SUGGESTIONS,
            colorHex = 0xFFF5B800L,
            iconKey = "bank",
            sortOrder = 0
        ),
        FinancialInstitution(
            id = "inst_davivienda",
            institutionKey = "davivienda",
            name = "Davivienda",
            countryCode = "CO",
            linkedPackageNames = listOf("com.davivienda.daviviendaapp"),
            smsSenders = listOf("85888", "898999", "davivienda"),
            routingMode = InstitutionRoutingMode.SUBACCOUNTS_WITH_SUGGESTIONS,
            colorHex = 0xFFD32F2FL,
            iconKey = "bank",
            sortOrder = 1
        ),
        FinancialInstitution(
            id = "inst_nu_co",
            institutionKey = "nu_co",
            name = "Nu Colombia",
            countryCode = "CO",
            linkedPackageNames = listOf("com.nu.production"),
            smsSenders = listOf("nu"),
            routingMode = InstitutionRoutingMode.SUBACCOUNTS_WITH_SUGGESTIONS,
            colorHex = 0xFF820AD1L,
            iconKey = "credit_card",
            sortOrder = 2
        ),
        FinancialInstitution(
            id = "inst_lulo",
            institutionKey = "lulo",
            name = "Lulo Bank",
            countryCode = "CO",
            linkedPackageNames = listOf("com.lulobank.app"),
            smsSenders = listOf("lulo"),
            routingMode = InstitutionRoutingMode.SUBACCOUNTS_WITH_SUGGESTIONS,
            colorHex = 0xFF00ACC1L,
            iconKey = "bank",
            sortOrder = 3
        ),
        FinancialInstitution(
            id = "inst_daviplata",
            institutionKey = "daviplata",
            name = "DaviPlata",
            countryCode = "CO",
            linkedPackageNames = listOf("com.davivienda.daviplataapp"),
            smsSenders = listOf("daviplata"),
            routingMode = InstitutionRoutingMode.SUBACCOUNTS_WITH_SUGGESTIONS,
            colorHex = 0xFFE53935L,
            iconKey = "wallet",
            sortOrder = 4
        ),
        FinancialInstitution(
            id = "inst_nequi",
            institutionKey = "nequi",
            name = "Nequi",
            countryCode = "CO",
            linkedPackageNames = listOf("com.nequi.MobileApp"),
            smsSenders = listOf("85954", "nequi"),
            routingMode = InstitutionRoutingMode.SUBACCOUNTS_WITH_SUGGESTIONS,
            colorHex = 0xFF7B1FA2L,
            iconKey = "wallet",
            sortOrder = 5
        )
    )

    val bankPresetsCatalog: List<FinancialInstitution> = defaultColombianInstitutions + listOf(
        FinancialInstitution(
            id = "inst_bbva",
            institutionKey = "bbva_co",
            name = "BBVA",
            countryCode = "CO",
            linkedPackageNames = listOf("com.bbva.bbvacontigo", "co.com.bbva.mb"),
            smsSenders = listOf("bbva"),
            routingMode = InstitutionRoutingMode.SUBACCOUNTS_WITH_SUGGESTIONS,
            colorHex = 0xFF1565C0L,
            iconKey = "bank"
        ),
        FinancialInstitution(
            id = "inst_bogota",
            institutionKey = "banco_bogota",
            name = "Banco de Bogotá",
            countryCode = "CO",
            linkedPackageNames = listOf("com.bancodebogota.bancamovil"),
            smsSenders = listOf("banco de bogota", "bdb"),
            routingMode = InstitutionRoutingMode.SUBACCOUNTS_WITH_SUGGESTIONS,
            colorHex = 0xFF0D47A1L,
            iconKey = "bank"
        ),
        FinancialInstitution(
            id = "inst_occidente",
            institutionKey = "banco_occidente",
            name = "Banco de Occidente",
            countryCode = "CO",
            linkedPackageNames = listOf("com.grupoaval.log.bancamovil", "com.grupoaval.boccidente.bancamovil"),
            smsSenders = listOf("banco de occidente", "boccidente", "occidente"),
            routingMode = InstitutionRoutingMode.SUBACCOUNTS_WITH_SUGGESTIONS,
            colorHex = 0xFF1976D2L,
            iconKey = "bank"
        ),
        FinancialInstitution(
            id = "inst_falabella",
            institutionKey = "banco_falabella",
            name = "Banco Falabella",
            countryCode = "CO",
            linkedPackageNames = listOf("com.bancofalabella.mobile.co", "cl.bancofalabella.bfchile"),
            smsSenders = listOf("banco falabella", "falabella", "cmr"),
            routingMode = InstitutionRoutingMode.SUBACCOUNTS_WITH_SUGGESTIONS,
            colorHex = 0xFF388E3CL,
            iconKey = "credit_card"
        ),
        FinancialInstitution(
            id = "inst_colpatria",
            institutionKey = "colpatria",
            name = "Scotiabank Colpatria",
            countryCode = "CO",
            linkedPackageNames = listOf("com.scotiabank.colpatria"),
            smsSenders = listOf("colpatria", "scotiabank"),
            routingMode = InstitutionRoutingMode.SUBACCOUNTS_WITH_SUGGESTIONS,
            colorHex = 0xFFC62828L,
            iconKey = "bank"
        ),
        FinancialInstitution(
            id = "inst_itau",
            institutionKey = "itau_co",
            name = "Itaú Colombia",
            countryCode = "CO",
            linkedPackageNames = listOf("com.itauco.personalbank"),
            smsSenders = listOf("itau"),
            routingMode = InstitutionRoutingMode.SUBACCOUNTS_WITH_SUGGESTIONS,
            colorHex = 0xFFEF6C00L,
            iconKey = "bank"
        ),
        FinancialInstitution(
            id = "inst_caja_social",
            institutionKey = "banco_caja_social",
            name = "Banco Caja Social",
            countryCode = "CO",
            linkedPackageNames = listOf("com.bancocajasocial.bcs"),
            smsSenders = listOf("caja social", "bcs"),
            routingMode = InstitutionRoutingMode.SUBACCOUNTS_WITH_SUGGESTIONS,
            colorHex = 0xFF0288D1L,
            iconKey = "bank"
        ),
        FinancialInstitution(
            id = "inst_av_villas",
            institutionKey = "av_villas",
            name = "AV Villas",
            countryCode = "CO",
            linkedPackageNames = listOf("com.avvillas.bancamovil"),
            smsSenders = listOf("av villas", "avvillas"),
            routingMode = InstitutionRoutingMode.SUBACCOUNTS_WITH_SUGGESTIONS,
            colorHex = 0xFFD32F2FL,
            iconKey = "bank"
        ),
        FinancialInstitution(
            id = "inst_popular",
            institutionKey = "banco_popular",
            name = "Banco Popular",
            countryCode = "CO",
            linkedPackageNames = listOf("com.grupoaval.bancopopular"),
            smsSenders = listOf("banco popular"),
            routingMode = InstitutionRoutingMode.SUBACCOUNTS_WITH_SUGGESTIONS,
            colorHex = 0xFF2E7D32L,
            iconKey = "bank"
        ),
        FinancialInstitution(
            id = "inst_rappipay",
            institutionKey = "rappipay",
            name = "RappiPay",
            countryCode = "CO",
            linkedPackageNames = listOf("com.grability.rappi"),
            smsSenders = listOf("rappipay", "rappicard"),
            routingMode = InstitutionRoutingMode.SUBACCOUNTS_WITH_SUGGESTIONS,
            colorHex = 0xFFFF5722L,
            iconKey = "credit_card"
        ),
        FinancialInstitution(
            id = "inst_uala",
            institutionKey = "uala_co",
            name = "Ualá",
            countryCode = "CO",
            linkedPackageNames = listOf("ar.com.uala"),
            smsSenders = listOf("uala"),
            routingMode = InstitutionRoutingMode.SUBACCOUNTS_WITH_SUGGESTIONS,
            colorHex = 0xFF1E88E5L,
            iconKey = "wallet"
        ),
        FinancialInstitution(
            id = "inst_pibank",
            institutionKey = "pibank_co",
            name = "Pibank",
            countryCode = "CO",
            linkedPackageNames = listOf("co.pibank.app"),
            smsSenders = listOf("pibank"),
            routingMode = InstitutionRoutingMode.SUBACCOUNTS_WITH_SUGGESTIONS,
            colorHex = 0xFF00897BL,
            iconKey = "bank"
        ),
        FinancialInstitution(
            id = "inst_littio",
            institutionKey = "littio",
            name = "Littio",
            countryCode = "CO",
            linkedPackageNames = listOf("co.littio.app"),
            smsSenders = listOf("littio"),
            routingMode = InstitutionRoutingMode.SUBACCOUNTS_WITH_SUGGESTIONS,
            colorHex = 0xFF3949ABL,
            iconKey = "wallet"
        ),
        FinancialInstitution(
            id = "inst_global66",
            institutionKey = "global66",
            name = "Global66",
            countryCode = "CO",
            linkedPackageNames = listOf("com.global66.app"),
            smsSenders = listOf("global66"),
            routingMode = InstitutionRoutingMode.SUBACCOUNTS_WITH_SUGGESTIONS,
            colorHex = 0xFF00ACC1L,
            iconKey = "wallet"
        )
    )
}
