package com.example.domain

import com.example.data.model.AccountType
import com.example.data.model.MerchantType
import com.example.data.model.PaymentMethod
import com.example.data.model.PurchaseChannel
import com.example.data.model.TransactionType
import java.util.Locale

data class ClassificationResult(
    val transactionType: TransactionType,
    val accountType: AccountType,
    val paymentMethod: PaymentMethod,
    val purchaseChannel: PurchaseChannel,
    val merchantDisplayName: String,
    val merchantType: MerchantType,
    val categoryId: String?,
    val subcategoryId: String?,
    val counterpartyAccount: String,
    val confidenceDelta: Float = 0f,
    val reviewReason: String? = null
)

private data class MerchantRuleHint(
    val tokens: List<String>,
    val canonicalName: String,
    val categoryId: String?,
    val subcategoryId: String?,
    val merchantType: MerchantType,
    val defaultChannel: PurchaseChannel
)

/**
 * Banking-grade deterministic transaction classification engine for Indian accounts, cards,
 * UPI (P2M vs P2A), IMPS/NEFT/RTGS transfers, credit card bill payments, investments,
 * ATM withdrawals, mandates, and self-transfers.
 *
 * Core accounting rule:
 *  - SELF_TRANSFER, CARD_BILL_PAYMENT, and TRANSFER carry categoryId = null so they are
 *    never mislabelled as arbitrary spending categories or double-counted in totals.
 *  - Credit card spends count as EXPENSE with accountType = CREDIT_CARD; paying the
 *    credit card bill later is classified as CARD_BILL_PAYMENT (not an expense).
 */
object TransactionClassifier {

    private val selfTransferPhraseRegex = Regex(
        """\b(self[\s-]?transfer|own\s+account|own\s+a/c|to\s+your\s+(?:own\s+)?(?:a/c|account|savings|bank)|trf\s+to\s+own|internal\s+transfer|linked\s+account|between\s+your\s+accounts|sweep[\s-]?in|sweep[\s-]?out|auto[\s-]?sweep)\b""",
        RegexOption.IGNORE_CASE
    )
    private val addMoneyWalletRegex = Regex(
        """\b(add(?:ed)?\s+money|wallet\s+(?:load|top[\s-]?up|recharge)|loaded\s+(?:to|into)\s+(?:paytm|amazon\s+pay|phonepe|mobikwik|wallet))\b""",
        RegexOption.IGNORE_CASE
    )
    private val cardBillPaymentRegex = Regex(
        """\b(credit\s*card\s*(?:bill|payment|pmt|dues|settlement)|cc\s*(?:bill|payment|pmt)|towards\s+(?:your\s+)?(?:[a-z]+\s+)?(?:credit\s*)?card|payment\s+(?:of|received\s+towards).*(?:credit\s*)?card|card\s+bill\s+pay|cred\s+(?:club|pay|cc)|billdesk[\s/*-]*cc|autopay.*credit\s*card|nach.*credit\s*card)\b""",
        RegexOption.IGNORE_CASE
    )
    private val cardPaymentCredSenderRegex = Regex(
        """\b(cred|dreamplug|cheq|billdesk)\b""",
        RegexOption.IGNORE_CASE
    )
    private val bankTransferRailRegex = Regex(
        """\b(imps|neft|rtgs|fund\s+transfer|f/t|bank\s+transfer|inb\s+trf|tpt)\b""",
        RegexOption.IGNORE_CASE
    )
    private val investmentRegex = Regex(
        """\b(zerodha|groww|upstox|kuvera|coin\s+by\s+zerodha|angel\s*one|icici\s*direct|hdfc\s*sec|mutual\s*fund|sip\b|nifty|ppf\b|nps\b|epf\b|fixed\s+deposit|fd\s+booked|rd\s+instal|recurring\s+deposit|sovereign\s+gold|sgb|digital\s+gold|safegold|safe\s+gold|mmtc[\s-]*pamp|augmont|gullak|jar\s+app|gold\s+(?:sip|saving|scheme|invest|coin|bar)|bullion|smallcase|et\s*money|indmoney|iccl|bse\s*starmf|nse\s*mf|clearing\s*corp|margadarsi|chit\s+fund)\b""",
        RegexOption.IGNORE_CASE
    )
    private val salaryRegex = Regex(
        """\b(salary|sal\s+cr|payroll|neft.*salary|monthly\s+sal|stipend|dividend|int\.?\s*pd|interest\s+credited|interest\s+pd|sb\s*int|savings\s+interest|bonus\s+cr)\b""",
        RegexOption.IGNORE_CASE
    )
    private val feeRegex = Regex(
        """\b(annual\s+fee|renewal\s+fee|late\s+(?:payment\s+)?fee|finance\s+charge|forex\s+markup|fx\s+markup|gst\s+on|sms\s+charge|service\s+charge|penalty|bounce\s+charge|non[\s-]?maintenance|min(?:imum)?\s+balance\s+charge|convenience\s+fee|cash\s+advance\s+fee|overlimit\s+fee|debit\s+card\s+fee|ecs\s+return|nach\s+return|interest\s+charged)\b""",
        RegexOption.IGNORE_CASE
    )
    private val reversalRegex = Regex(
        """\b(reversed|reversal|auto[\s-]?rev|failed.*(?:debit|txn|will\s+be\s+reversed)|declined.*reversed|chargeback|unsuccessful.*refund)\b""",
        RegexOption.IGNORE_CASE
    )
    private val refundRegex = Regex(
        """\b(refund(?:ed)?|cashback\s+credited|reward\s+credit|merchant\s+credit|credit\s+note|cr\s+adjustment)\b""",
        RegexOption.IGNORE_CASE
    )
    private val atmRegex = Regex(
        """\b(atm|cash\s+wdl|cash\s+withdraw(?:al|n)?|nfs/cash|cardless\s+cash)\b""",
        RegexOption.IGNORE_CASE
    )
    private val autoDebitRegex = Regex(
        """\b(auto[\s-]?debit|autopay|e[\s-]?mandate|standing\s+instruction|\bsi\b|nach|ecs|recurring\s+payment|upi\s+autopay)\b""",
        RegexOption.IGNORE_CASE
    )
    private val creditCardSignalRegex = Regex(
        """\b(credit\s*card|cc\s*x*\d{3,4}|cc\s+txn|avl\.?\s*lmt|avl\.?\s*limit|avail(?:able)?\s+limit|credit\s+limit|total\s+lmt|card\s+ending|card\s+x{1,4}\d{3,4}|spent\s+(?:rs\.?|inr|₹).*on\s+(?:your\s+)?[a-z]+\s+bank\s+card|on\s+[a-z]+\s+card\s+x*\d{3,4})\b""",
        RegexOption.IGNORE_CASE
    )
    private val debitCardSignalRegex = Regex(
        """\b(debit\s*card|dc\s*x*\d{3,4}|pos\s+txn|pos/|ecom\s+dc|atm\s+card|purchase\s+via\s+debit)\b""",
        RegexOption.IGNORE_CASE
    )
    private val savingsSignalRegex = Regex(
        """\b(savings\s*(?:a/c|account|bank)|\bsb\s*a/c\b|avl\.?\s*bal|available\s+balance|avail(?:able)?\s+bal|total\s+bal|clear\s+bal|a/c\s*(?:no\.?)?\s*[x*]*\d{3,4}|acct\s*[x*]*\d{3,4})\b""",
        RegexOption.IGNORE_CASE
    )
    private val currentAccountRegex = Regex(
        """\b(current\s*(?:a/c|account)|\bca\s*a/c\b|\bcorp\s*a/c\b)\b""",
        RegexOption.IGNORE_CASE
    )
    private val walletSignalRegex = Regex(
        """\b(paytm\s+wallet|amazon\s+pay\s+balance|phonepe\s+wallet|mobikwik|freecharge|olamoney|prepaid\s+card|forex\s+card|gift\s+card)\b""",
        RegexOption.IGNORE_CASE
    )
    private val upiSignalRegex = Regex(
        """\b(upi|vpa|bhim|okaxis|okhdfcbank|okicici|oksbi|@ybl|@ibl|@axl|@paytm|@apl|@upi|@kotak|@jupiter|@slice)\b""",
        RegexOption.IGNORE_CASE
    )
    private val upiP2aRegex = Regex("""\bupi/p2a\b""", RegexOption.IGNORE_CASE)
    private val upiP2mRegex = Regex("""\bupi/p2m\b""", RegexOption.IGNORE_CASE)
    private val fromToAccountsRegex = Regex(
        """from\s+(?:[a-z]+\s+)?(?:a/c|acct|account)\s*[x*]*(\d{3,4}).{1,30}to\s+(?:your\s+)?(?:[a-z]+\s+)?(?:a/c|acct|account)\s*[x*]*(\d{3,4})""",
        RegexOption.IGNORE_CASE
    )
    private val gatewayNoiseRegex = Regex(
        """^(razorpay|rzp|payu|payubiz|cashfree|ccavenue|billdesk|instamojo|stripe|phonepe\*|paytm\*|gpay\*|juspay|bharatpe|mobikwik)\b""",
        RegexOption.IGNORE_CASE
    )
    private val bankWords = listOf(
        "HDFC", "ICICI", "SBI", "AXIS", "KOTAK", "IDFC", "YES", "INDUSIND",
        "PNB", "BOB", "BARODA", "CANARA", "UNION", "FEDERAL", "RBL", "HSBC",
        "CITI", "AMEX", "ONECARD", "SLICE", "JUPITER", "FI"
    )

    private val merchantCatalog: List<MerchantRuleHint> = listOf(
        // --- Gold & Jewellery (Hyderabad & India) ---
        MerchantRuleHint(
            listOf("tanishq", "malabar gold", "malabar", "kalyan jewell", "kalyan", "lalithaa", "lalitha jewell", "joyalukkas", "jos alukkas", "bhima jewell", "grt jewell", "mangatrai", "pmj jewels", "p.m.j", "caratlane", "bluestone", "senco", "pc jeweller", "jeweller", "jewellers", "jewellery", "jewelry", "jewels", "gold", "silver", "bullion", "safegold", "gullak", "mmtc", "augmont"),
            "Gold & Jewellery", "cat_gold", "sub_gold_jewellery", MerchantType.STORE, PurchaseChannel.OFFLINE
        ),

        // --- Chicken, Meat, Fish & Poultry (put before generic restaurant/food!) ---
        MerchantRuleHint(
            listOf("chicken", "mutton", "meat", "fish", "prawn", "prawns", "seafood", "eggs", "egg", "halal", "broiler", "poultry", "butcher", "fresh to home", "freshtohome", "licious", "tender cuts", "tendercuts", "meatigo", "sneha chicken", "sneha", "suguna", "venkys", "venky's", "zam zam meat"),
            "Chicken & Meat", "cat_groceries", "sub_meat", MerchantType.STORE, PurchaseChannel.OFFLINE
        ),

        // --- Vegetables, Fruits, Kirana & Daily Provisions ---
        MerchantRuleHint(
            listOf("vegetable", "vegetables", "veggie", "veggies", "veg", "sabzi", "sabji", "fruit", "fruits", "rythu", "rythu bazaar", "kisan", "organic", "fresh market", "farm fresh", "mandi"),
            "Vegetables & Fruits", "cat_groceries", "sub_vegetables", MerchantType.SUPERMARKET, PurchaseChannel.OFFLINE
        ),
        MerchantRuleHint(
            listOf("milk", "dairy", "paneer", "curd", "dahi", "ghee", "butter", "amul", "heritage dairy", "heritage", "dodla", "vijaya dairy", "creamline", "jersey", "nandini", "country delight", "sangam dairy", "milkmist", "sids farm", "sid's farm", "akshayakalpa"),
            "Milk & Dairy", "cat_groceries", "sub_dairy", MerchantType.STORE, PurchaseChannel.OFFLINE
        ),
        MerchantRuleHint(
            listOf("blinkit", "grofers"), "Blinkit", "cat_groceries", "sub_supermarket", MerchantType.SUPERMARKET, PurchaseChannel.ONLINE
        ),
        MerchantRuleHint(
            listOf("zepto", "kiranakart"), "Zepto", "cat_groceries", "sub_supermarket", MerchantType.SUPERMARKET, PurchaseChannel.ONLINE
        ),
        MerchantRuleHint(
            listOf("instamart"), "Swiggy Instamart", "cat_groceries", "sub_supermarket", MerchantType.SUPERMARKET, PurchaseChannel.ONLINE
        ),
        MerchantRuleHint(
            listOf("bigbasket", "bbdaily", "bbnow"), "BigBasket", "cat_groceries", "sub_supermarket", MerchantType.SUPERMARKET, PurchaseChannel.ONLINE
        ),
        MerchantRuleHint(
            listOf("dmart", "d-mart", "avenue supermarts"), "D-Mart", "cat_groceries", "sub_supermarket", MerchantType.SUPERMARKET, PurchaseChannel.OFFLINE
        ),
        MerchantRuleHint(
            listOf("ratnadeep"), "Ratnadeep", "cat_groceries", "sub_supermarket", MerchantType.SUPERMARKET, PurchaseChannel.OFFLINE
        ),
        MerchantRuleHint(
            listOf("vijetha"), "Vijetha", "cat_groceries", "sub_supermarket", MerchantType.SUPERMARKET, PurchaseChannel.OFFLINE
        ),
        MerchantRuleHint(
            listOf("qmart", "q-mart", "balaji grand", "reliance smart", "smart bazaar", "reliance fresh", "jiomart", "more retail", "more mega", "spar hyper", "spencer", "star bazaar", "lulu hyper", "natures basket", "supermarket", "super market", "hypermarket", "grocery", "groceries", "mini mart", "mart", "bazaar", "bazar"),
            "Supermarket", "cat_groceries", "sub_supermarket", MerchantType.SUPERMARKET, PurchaseChannel.OFFLINE
        ),
        MerchantRuleHint(
            listOf("kirana", "general store", "gen store", "provision", "provisions", "ration", "rice", "atta", "flour", "oil mill", "spices", "masala", "dry fruit", "water can", "bisleri", "kinley", "mineral water"),
            "Kirana & Provisions", "cat_groceries", "sub_kirana", MerchantType.STORE, PurchaseChannel.OFFLINE
        ),

        // --- Insurance (Health, Life/Term, Motor/Vehicle, Home & General — BEFORE Hospital/Health!) ---
        MerchantRuleHint(
            listOf("star health", "care health", "niva bupa", "max bupa", "aditya birla health", "manipalcigna", "health insurance", "mediclaim", "medical insurance", "health policy", "health prem"),
            "Health Insurance", "cat_insurance", "sub_health_ins", MerchantType.UTILITY_PROVIDER, PurchaseChannel.ONLINE
        ),
        MerchantRuleHint(
            listOf("lic of india", "lic premium", "licindia", "lic", "hdfc life", "icici pru", "icici prudential", "sbi life", "max life", "tata aia", "bajaj allianz life", "kotak life", "pnb metlife", "canara hsbc", "term plan", "term insurance", "life insurance", "endowment", "ulip"),
            "Life Insurance", "cat_insurance", "sub_life_ins", MerchantType.UTILITY_PROVIDER, PurchaseChannel.ONLINE
        ),
        MerchantRuleHint(
            listOf("acko", "go digit", "digit insurance", "motor insurance", "car insurance", "bike insurance", "vehicle insurance", "two wheeler ins", "third party ins"),
            "Vehicle Insurance", "cat_insurance", "sub_vehicle_ins", MerchantType.UTILITY_PROVIDER, PurchaseChannel.ONLINE
        ),
        MerchantRuleHint(
            listOf("policybazaar", "policy bazaar", "bajaj allianz", "hdfc ergo", "icici lombard", "tata aig", "new india assurance", "united india ins", "oriental ins", "national insurance", "sbi general", "reliance general", "cholamandalam", "chola ms", "iffco tokio", "insurance", "policy renewal", "ins prem", "premium"),
            "Insurance", "cat_insurance", "sub_home_ins", MerchantType.UTILITY_PROVIDER, PurchaseChannel.ONLINE
        ),

        // --- Pharma, Hospitals, Clinics & Diagnostics (Hyderabad & India) ---
        MerchantRuleHint(
            listOf("medplus"), "MedPlus", "cat_health", "sub_pharmacy", MerchantType.PHARMACY, PurchaseChannel.OFFLINE
        ),
        MerchantRuleHint(
            listOf("apollo pharmacy", "apollo"), "Apollo Pharmacy", "cat_health", "sub_pharmacy", MerchantType.PHARMACY, PurchaseChannel.OFFLINE
        ),
        MerchantRuleHint(
            listOf("pharma", "pharmacy", "medical", "medicals", "medicine", "medicines", "meds", "chemist", "druggist", "hetero", "wellness forever", "netmeds", "1mg", "pharmeasy", "tablet", "surgical"),
            "Pharmacy", "cat_health", "sub_pharmacy", MerchantType.PHARMACY, PurchaseChannel.OFFLINE
        ),
        MerchantRuleHint(
            listOf("vijaya diagnostic", "tenet diagnostic", "lucid", "aarthi scans", "dr lal", "thyrocare", "metropolis", "diagnostic", "diagnostics", "pathology", "lab", "labs", "mri", "xray", "x-ray", "blood test", "scan center", "scan centre"),
            "Labs & Diagnostics", "cat_health", "sub_diagnostics", MerchantType.PHARMACY, PurchaseChannel.OFFLINE
        ),
        MerchantRuleHint(
            listOf("yashoda", "kims", "aig hospital", "aig", "care hospital", "continental hospital", "rainbow hospital", "fernandez", "nims", "osmania", "gandhi hospital", "lv prasad", "sunshine hospital", "medicover", "omni hospital", "gleneagles", "asian institute", "practo", "manipal", "fortis", "max hospital", "narayana", "cloudnine", "hospital", "hosp", "clinic", "nursing home", "dental", "dentist", "eye care", "optical", "lenskart", "titan eye", "physio", "physiotherapy", "doctor", "dr", "consultation", "health", "healthcare", "wellness", "ayurved", "homeo", "unani", "vaccine", "ortho", "gym", "fitness", "cultfit", "cult.fit", "yoga"),
            "Hospital & Health", "cat_health", "sub_hospital", MerchantType.PHARMACY, PurchaseChannel.OFFLINE
        ),

        // --- Food Delivery, Hyderabad Biryani, Restaurants, Cafes & Bakeries ---
        MerchantRuleHint(listOf("swiggy", "bundl"), "Swiggy", "cat_food", "sub_food_delivery", MerchantType.FOOD_DELIVERY, PurchaseChannel.ONLINE),
        MerchantRuleHint(listOf("zomato", "eternal"), "Zomato", "cat_food", "sub_food_delivery", MerchantType.FOOD_DELIVERY, PurchaseChannel.ONLINE),
        MerchantRuleHint(
            listOf("karachi bakery", "pista house", "subhan bakery", "niloufer", "nimrah", "irani", "chai", "tea", "bakery", "bakers", "baker", "cake", "sweets", "sweet house", "mithai", "pulla reddy", "dadus", "haldiram", "bikaner", "agrawala", "juice", "lassi", "ice cream", "cream stone", "naturals ice", "kulfi", "baskin", "paan", "starbucks", "third wave", "blue tokai", "chaayos", "cafe coffee day", "ccd", "cafe", "coffee"),
            "Bakery & Chai", "cat_food", "sub_bakery", MerchantType.RESTAURANT, PurchaseChannel.OFFLINE
        ),
        MerchantRuleHint(
            listOf("biryani", "bawarchi", "paradise", "mehfil", "shah ghouse", "shadab", "chutneys", "kritunga", "meridian", "alfa hotel", "shawarma", "mandi", "arabian", "kebab", "grill", "tiffin", "udupi", "dosa", "idli", "vada", "eatsure", "faasos", "behrouz", "dominos", "pizza", "kfc", "mcdonald", "burger", "subway", "restaurant", "restro", "dhaba", "hotel", "kitchen", "mess", "canteen", "bistro", "momos", "eatery", "dine", "dining", "foods"),
            "Dining & Food", "cat_food", "sub_restaurants", MerchantType.RESTAURANT, PurchaseChannel.OFFLINE
        ),

        // --- Marketplaces, Retail Shopping, Apparel & Electronics (Hyderabad & India) ---
        MerchantRuleHint(listOf("amazon", "amzn"), "Amazon", "cat_shopping", null, MerchantType.MARKETPLACE, PurchaseChannel.ONLINE),
        MerchantRuleHint(listOf("flipkart", "fkrt"), "Flipkart", "cat_shopping", null, MerchantType.MARKETPLACE, PurchaseChannel.ONLINE),
        MerchantRuleHint(listOf("myntra"), "Myntra", "cat_shopping", "sub_clothing", MerchantType.MARKETPLACE, PurchaseChannel.ONLINE),
        MerchantRuleHint(
            listOf("ajio", "zudio", "westside", "uniqlo", "h&m", "zara", "pantaloons", "max fashion", "lifestyle", "shoppers stop", "nykaa", "meesho", "firstcry", "decathlon", "rs brothers", "south india shopping", "kalanjali", "textile", "garments", "saree", "silks", "kurta", "bata", "metro shoes", "footwear", "shoes", "apparel", "fashion", "clothing"),
            "Clothing & Retail", "cat_shopping", "sub_clothing", MerchantType.MARKETPLACE, PurchaseChannel.OFFLINE
        ),
        MerchantRuleHint(
            listOf("croma", "bajaj electronics", "reliance digital", "vijay sales", "pai international", "poorvika", "sangeetha", "lot mobiles", "apple store", "samsung", "electronics", "mobile", "laptop", "computer", "charger"),
            "Electronics Store", "cat_shopping", "sub_electronics", MerchantType.STORE, PurchaseChannel.OFFLINE
        ),
        MerchantRuleHint(
            listOf("ikea", "urban ladder", "pepperfry", "home centre", "wakefit", "furniture", "mattress", "kitchenware", "crockery"),
            "Home & Living", "cat_shopping", "sub_household", MerchantType.STORE, PurchaseChannel.OFFLINE
        ),

        // --- Transport, Hyderabad Metro, Fuel & Tolls ---
        MerchantRuleHint(listOf("uber"), "Uber", "cat_transport", "sub_cab", MerchantType.TRANSPORT_PROVIDER, PurchaseChannel.ONLINE),
        MerchantRuleHint(listOf("ola cabs", "ani tech", "olacabs", "ola"), "Ola", "cat_transport", "sub_cab", MerchantType.TRANSPORT_PROVIDER, PurchaseChannel.ONLINE),
        MerchantRuleHint(
            listOf("rapido", "namma yatri", "blusmart", "hmrl", "hyderabad metro", "metro rail", "metro", "mmts", "tsrtc", "tgsrtc", "rtc", "bus", "auto", "cab", "taxi", "parking"),
            "Transport", "cat_transport", "sub_cab", MerchantType.TRANSPORT_PROVIDER, PurchaseChannel.OFFLINE
        ),
        MerchantRuleHint(
            listOf("hpcl", "hindustan petroleum", "bpcl", "bharat petroleum", "iocl", "indian oil", "shell india", "shell", "petrol", "diesel", "cng", "fuel", "filling station", "nayara", "puncture", "tyre", "tire", "car wash", "garage", "mechanic", "motors", "service station", "auto care"),
            "Fuel & Vehicle", "cat_transport", "sub_fuel", MerchantType.FUEL_STATION, PurchaseChannel.OFFLINE
        ),

        // --- Travel ---
        MerchantRuleHint(listOf("irctc", "rail", "railway"), "IRCTC", "cat_travel", null, MerchantType.TRANSPORT_PROVIDER, PurchaseChannel.ONLINE),
        MerchantRuleHint(listOf("indigo", "interglobe", "air india", "vistara", "akasa", "spicejet", "flight", "airline"), "Airlines", "cat_travel", null, MerchantType.TRANSPORT_PROVIDER, PurchaseChannel.ONLINE),
        MerchantRuleHint(listOf("makemytrip", "mmt", "goibibo", "cleartrip", "ixigo", "easemytrip", "redbus", "abhibus", "airbnb", "booking.com", "oyo", "treebo", "fabhotel", "resort", "lodge"), "Travel Booking", "cat_travel", null, MerchantType.MARKETPLACE, PurchaseChannel.ONLINE),

        // --- Loans, EMIs & Government Taxes ---
        MerchantRuleHint(
            listOf("home loan", "housing loan", "lic hfl", "hdfc ltd", "pnb housing", "bajaj housing", "sbi home loan", "can fin"),
            "Home Loan EMI", "cat_financial", "sub_home_loan", MerchantType.BANK, PurchaseChannel.ONLINE
        ),
        MerchantRuleHint(
            listOf("car loan", "auto loan", "vehicle loan", "bike loan", "two wheeler loan"),
            "Vehicle Loan EMI", "cat_financial", "sub_vehicle_loan", MerchantType.BANK, PurchaseChannel.ONLINE
        ),
        MerchantRuleHint(
            listOf("personal loan", "pl emi", "instant loan emi"),
            "Personal Loan EMI", "cat_financial", "sub_personal_loan", MerchantType.BANK, PurchaseChannel.ONLINE
        ),
        MerchantRuleHint(
            listOf("bajaj finserv", "bajaj finance", "bfl emi", "tvs credit", "hdb financial", "lazypay", "simpl", "kreditbee", "navi loan", "fibe", "loan emi", "emi debit", "equated monthly", "emi", "instalment", "installment"),
            "EMI / Installment", "cat_financial", "sub_emi", MerchantType.BANK, PurchaseChannel.ONLINE
        ),
        MerchantRuleHint(
            listOf("income tax", "nsdl tax", "tin nsdl", "cbdt", "gst payment", "advance tax", "self assessment", "e-challan", "challan", "rto fee", "passport fee", "epfo"),
            "Tax / Govt Payment", "cat_financial", "sub_taxes", MerchantType.UTILITY_PROVIDER, PurchaseChannel.ONLINE
        ),

        // --- Bills & Utilities (Each utility mapped to its OWN clear subcategory!) ---
        MerchantRuleHint(
            listOf("tsspdcl", "tgspdcl", "tsnpdcl", "tgnpdcl", "bescom", "tata power", "adani electricity", "mahavitaran", "msedcl", "bses", "cesc", "tneb", "uppcl", "apspdcl", "apepdcl", "electricity", "electric bill", "power bill", "current bill"),
            "Electricity Bill", "cat_bills", "sub_electricity", MerchantType.UTILITY_PROVIDER, PurchaseChannel.ONLINE
        ),
        MerchantRuleHint(
            listOf("hmwssb", "bwssb", "jal board", "delhi jal", "water board", "water bill", "water tax", "sewerage", "water supply", "metro water"),
            "Water Bill", "cat_bills", "sub_water", MerchantType.UTILITY_PROVIDER, PurchaseChannel.ONLINE
        ),
        MerchantRuleHint(
            listOf("bhagyanagar gas", "bgl", "indane", "bharatgas", "bharat gas", "hp gas", "hpgas", "mahanagar gas", "igl", "adani gas", "gujarat gas", "gail gas", "piped gas", "png bill", "lpg", "cylinder", "gas bill", "gas agency"),
            "Gas & LPG", "cat_bills", "sub_gas", MerchantType.UTILITY_PROVIDER, PurchaseChannel.ONLINE
        ),
        MerchantRuleHint(
            listOf("act fibernet", "jiofiber", "jio fiber", "airtel xstream", "xstream fiber", "hathway", "excitel", "you broadband", "spectra", "broadband", "fibernet", "fiber", "wifi", "wi-fi", "internet bill"),
            "Broadband & WiFi", "cat_bills", "sub_internet", MerchantType.UTILITY_PROVIDER, PurchaseChannel.ONLINE
        ),
        MerchantRuleHint(
            listOf("tata play", "tataplay", "tata sky", "tatasky", "dish tv", "dishtv", "airtel dth", "sun direct", "d2h", "videocon d2h", "cable tv", "cable bill", "dth"),
            "DTH & Cable TV", "cat_bills", "sub_dth", MerchantType.UTILITY_PROVIDER, PurchaseChannel.ONLINE
        ),
        MerchantRuleHint(
            listOf("ghmc", "bbmp", "bmc", "hmc", "pcc", "cdma", "municipal", "municipality", "property tax", "house tax", "trade license", "sanitation"),
            "Municipal / Property Tax", "cat_bills", "sub_municipal", MerchantType.UTILITY_PROVIDER, PurchaseChannel.ONLINE
        ),
        MerchantRuleHint(
            listOf("fastag", "nhai", "toll plaza", "toll", "orr toll", "highway toll"),
            "FASTag & Toll", "cat_bills", "sub_fastag", MerchantType.UTILITY_PROVIDER, PurchaseChannel.ONLINE
        ),
        MerchantRuleHint(
            listOf("landline", "mtnl", "bsnl landline", "fixed line"),
            "Landline Bill", "cat_bills", "sub_landline", MerchantType.UTILITY_PROVIDER, PurchaseChannel.ONLINE
        ),
        MerchantRuleHint(listOf("airtel", "bharti airtel"), "Airtel", "cat_bills", "sub_mobile", MerchantType.UTILITY_PROVIDER, PurchaseChannel.ONLINE),
        MerchantRuleHint(listOf("jio", "reliance jio"), "Jio", "cat_bills", "sub_mobile", MerchantType.UTILITY_PROVIDER, PurchaseChannel.ONLINE),
        MerchantRuleHint(
            listOf("vodafone", "vi", "bsnl", "recharge", "prepaid", "postpaid", "mobile bill", "talktime", "data pack"),
            "Mobile Recharge", "cat_bills", "sub_mobile", MerchantType.UTILITY_PROVIDER, PurchaseChannel.ONLINE
        ),

        // --- Subscriptions & Entertainment ---
        MerchantRuleHint(listOf("netflix"), "Netflix", "cat_entertainment", "sub_subscriptions", MerchantType.SUBSCRIPTION, PurchaseChannel.ONLINE),
        MerchantRuleHint(listOf("spotify"), "Spotify", "cat_entertainment", "sub_subscriptions", MerchantType.SUBSCRIPTION, PurchaseChannel.ONLINE),
        MerchantRuleHint(listOf("youtube", "google play", "apple.com/bill", "icloud", "disney", "hotstar", "jiohotstar", "prime video", "sony liv", "zee5", "chatgpt", "openai"), "Subscription", "cat_entertainment", "sub_subscriptions", MerchantType.SUBSCRIPTION, PurchaseChannel.ONLINE),
        MerchantRuleHint(listOf("bookmyshow", "pvr", "inox", "amb cinemas", "asian cinemas", "prasads", "cinema", "theatre", "movie", "district"), "Movies & Events", "cat_entertainment", null, MerchantType.SUBSCRIPTION, PurchaseChannel.ONLINE),

        // --- Personal Care & Home Services ---
        MerchantRuleHint(
            listOf("salon", "saloon", "barber", "haircut", "spa", "parlour", "parlor", "grooming", "beauty", "naturals salon", "green trends", "jawed habib", "urban company", "urbanclap", "laundry", "dry clean", "ironing", "dhobi", "tailor"),
            "Personal Care", "cat_personal", null, MerchantType.STORE, PurchaseChannel.OFFLINE
        ),

        // --- Housing, Rent & Household Repairs ---
        MerchantRuleHint(
            listOf("nobroker", "mygate", "magicbricks", "rent", "maintenance", "society", "apartment", "hostel", "pg", "colive", "stanza", "plumber", "electrician", "carpenter", "hardware", "asian paints", "pest control", "maid", "housekeeping"),
            "Housing / Rent", "cat_housing", null, MerchantType.UTILITY_PROVIDER, PurchaseChannel.ONLINE
        ),

        // --- Education ---
        MerchantRuleHint(
            listOf("coursera", "udemy", "byju", "unacademy", "school", "tuition", "coaching", "college", "university", "academy", "institute", "narayana", "chaitanya", "allen", "fiitjee", "stationery", "stationary", "book stall", "books", "xerox", "exam fee"),
            "Education", "cat_education", null, MerchantType.EDUCATION, PurchaseChannel.ONLINE
        ),

        // --- Family, Charity & Religious ---
        MerchantRuleHint(
            listOf("masjid", "mosque", "temple", "church", "zakat", "sadaqah", "charity", "donation", "ngo", "trust"),
            "Family & Charity", "cat_family", null, MerchantType.UNKNOWN, PurchaseChannel.OFFLINE
        )
    )

    private val debitedFromBankAccountRegex = Regex(
        """\b(?:debited|deducted|transferred|trf|paid|sent)\s+(?:from|frm)\s+(?:your\s+)?(?!(?:credit|debit|prepaid|forex|card)\b)(?:[a-z]+\s+)?(?:a/c|acct|account|sb\s*a/c|savings)\b""",
        RegexOption.IGNORE_CASE
    )

    fun detectAccountType(
        lowerBody: String,
        senderUpper: String,
        paymentMethodHint: PaymentMethod = PaymentMethod.UNKNOWN
    ): AccountType {
        // If money is explicitly debited from a bank account (e.g., "debited from A/c XX4821 towards CRED credit card bill"),
        // the source account is that bank account — NOT the destination credit card.
        if (currentAccountRegex.containsMatchIn(lowerBody)) return AccountType.CURRENT_ACCOUNT
        if (debitedFromBankAccountRegex.containsMatchIn(lowerBody)) return AccountType.SAVINGS_ACCOUNT

        // Strongest signals first
        if (creditCardSignalRegex.containsMatchIn(lowerBody)) return AccountType.CREDIT_CARD
        if (walletSignalRegex.containsMatchIn(lowerBody) || paymentMethodHint == PaymentMethod.WALLET) return AccountType.WALLET
        if (atmRegex.containsMatchIn(lowerBody)) return AccountType.SAVINGS_ACCOUNT
        if (debitCardSignalRegex.containsMatchIn(lowerBody)) return AccountType.SAVINGS_ACCOUNT
        if (savingsSignalRegex.containsMatchIn(lowerBody)) return AccountType.SAVINGS_ACCOUNT
        if (paymentMethodHint == PaymentMethod.CREDIT_CARD) return AccountType.CREDIT_CARD
        if (paymentMethodHint == PaymentMethod.CASH) return AccountType.CASH
        if (lowerBody.contains("loan") && lowerBody.contains("emi")) return AccountType.LOAN
        if (upiSignalRegex.containsMatchIn(lowerBody) && !senderUpper.contains("CARD")) return AccountType.SAVINGS_ACCOUNT
        if (bankTransferRailRegex.containsMatchIn(lowerBody)) return AccountType.SAVINGS_ACCOUNT
        if (lowerBody.contains("card") && !lowerBody.contains("debit")) return AccountType.CREDIT_CARD
        return AccountType.UNKNOWN
    }

    fun detectPaymentMethod(lowerBody: String, accountType: AccountType): PaymentMethod = when {
        autoDebitRegex.containsMatchIn(lowerBody) -> PaymentMethod.AUTO_DEBIT
        upiSignalRegex.containsMatchIn(lowerBody) -> PaymentMethod.UPI
        debitCardSignalRegex.containsMatchIn(lowerBody) -> PaymentMethod.DEBIT_CARD
        creditCardSignalRegex.containsMatchIn(lowerBody) || accountType == AccountType.CREDIT_CARD -> PaymentMethod.CREDIT_CARD
        bankTransferRailRegex.containsMatchIn(lowerBody) || lowerBody.contains("netbanking") || lowerBody.contains("net bank") -> PaymentMethod.NET_BANKING
        walletSignalRegex.containsMatchIn(lowerBody) || lowerBody.contains("wallet") -> PaymentMethod.WALLET
        lowerBody.contains("cheque") || lowerBody.contains("chq") -> PaymentMethod.CHEQUE
        else -> PaymentMethod.UNKNOWN
    }

    fun cleanMerchantName(raw: String): String {
        var s = raw
            .replace(Regex("""^(upi|pos|ecom|imps|neft|rtgs|inb|vpa|info|mb|ib|atm|ach|nach|ecs|bil|pay|to|at|for)[/\s:*_-]+""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""^(dr|cr|p2a|p2m)/\d+[/\s-]*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""^\d{6,}[/\s_-]+"""), "")
            .replace(Regex("""[/*_]+"""), " ")
            .replace(Regex("""\b(pvt\.?\s*ltd\.?|private\s+limited|limited|ltd\.?|llp|india\s+pvt|india|online|payments?|services?|solutions?|bangalore|bengaluru|mumbai|delhi|hyderabad|chennai|pune|kolkata|gurgaon|noida)\b""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b(on|ref|avl|bal|using|via|upi|not|you|if|call|sms|txn|utr|rrn|dated|dt|info|avail|limit|clear)\b.*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*\d{6,}.*$"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim(' ', '-', ',', '.', ';', ':', '|', '/', '\\')

        if (s.length < 2) return ""
        // Convert ALL-CAPS merchant strings into clean Title Case while keeping short acronyms
        if (s == s.uppercase(Locale.ROOT) && s.length > 4) {
            s = s.split(" ").joinToString(" ") { word ->
                if (word.length <= 3 && word.all { it.isLetter() } && word in setOf("ATM", "EMI", "LIC", "NPS", "PPF", "SIP", "UPI", "KFC", "PVR", "MTR", "HP", "BP", "VI")) {
                    word
                } else {
                    word.lowercase(Locale.ROOT).replaceFirstChar { it.titlecase(Locale.ROOT) }
                }
            }
        }
        return s.take(36)
    }

    /**
     * Classifies a single bank/UPI/card SMS body into structured financial semantics.
     */
    fun classify(
        sender: String,
        body: String,
        extractedMerchant: String,
        bankLabel: String,
        accountLabel: String,
        isCredit: Boolean,
        isDebit: Boolean
    ): ClassificationResult {
        val lower = body.lowercase(Locale.ROOT)
        val senderUpper = sender.uppercase(Locale.ROOT)

        val accountType = detectAccountType(lower, senderUpper)
        val paymentMethod = detectPaymentMethod(lower, accountType)
        val cleanExtracted = cleanMerchantName(extractedMerchant)
        val matchHaystack = "$cleanExtracted $lower".lowercase(Locale.ROOT)

        // 1. Reversal / failed-debit auto-refund
        if (reversalRegex.containsMatchIn(lower)) {
            return ClassificationResult(
                transactionType = TransactionType.REVERSAL,
                accountType = accountType,
                paymentMethod = paymentMethod,
                purchaseChannel = PurchaseChannel.NOT_APPLICABLE,
                merchantDisplayName = cleanExtracted.ifBlank { bankLabel.ifBlank { "Transaction Reversal" } },
                merchantType = MerchantType.BANK,
                categoryId = null,
                subcategoryId = null,
                counterpartyAccount = "",
                confidenceDelta = 0.05f,
                reviewReason = "Reversal detected — verify against original debit"
            )
        }

        // 2. Credit card bill payment (Savings -> Credit Card, or confirmation on Credit Card side)
        // Must run BEFORE generic expense/income so card bill payments NEVER double-count spend!
        val looksLikeCardBillPayment = cardBillPaymentRegex.containsMatchIn(lower) ||
            (isCredit && accountType == AccountType.CREDIT_CARD && lower.contains("payment") && !lower.contains("refund")) ||
            (isDebit && cardPaymentCredSenderRegex.containsMatchIn(matchHaystack) &&
                (lower.contains("card") || lower.contains("cred") || lower.contains("cheq")))

        if (looksLikeCardBillPayment) {
            val targetCard = extractCounterpartyCard(body, bankLabel)
            val display = when {
                targetCard.isNotBlank() -> "Card Bill Payment • $targetCard"
                bankLabel.isNotBlank() && isCredit -> "$bankLabel Card Bill Paid"
                else -> "Credit Card Bill Payment"
            }
            return ClassificationResult(
                transactionType = TransactionType.CARD_BILL_PAYMENT,
                accountType = accountType,
                paymentMethod = if (paymentMethod == PaymentMethod.CREDIT_CARD && isDebit) PaymentMethod.NET_BANKING else paymentMethod,
                purchaseChannel = PurchaseChannel.NOT_APPLICABLE,
                merchantDisplayName = display,
                merchantType = MerchantType.BANK,
                categoryId = null, // Never assign a spending category!
                subcategoryId = null,
                counterpartyAccount = targetCard,
                confidenceDelta = 0.14f,
                reviewReason = null
            )
        }

        // 3. Explicit self-transfer / own-account transfer / wallet load
        val fromToMatch = fromToAccountsRegex.find(body)
        val hasDistinctFromTo = fromToMatch != null && fromToMatch.groupValues[1] != fromToMatch.groupValues[2]
        val isSelfTransfer = selfTransferPhraseRegex.containsMatchIn(lower) ||
            hasDistinctFromTo ||
            addMoneyWalletRegex.containsMatchIn(lower)

        if (isSelfTransfer) {
            val counterparty = when {
                fromToMatch != null && hasDistinctFromTo -> "A/c ••${fromToMatch.groupValues[2]}"
                addMoneyWalletRegex.containsMatchIn(lower) -> "Wallet"
                else -> "Own Account"
            }
            val label = when {
                addMoneyWalletRegex.containsMatchIn(lower) -> "Wallet Top-up (Self)"
                fromToMatch != null && hasDistinctFromTo -> "Self Transfer • → ••${fromToMatch.groupValues[2]}"
                else -> "Self Transfer"
            }
            return ClassificationResult(
                transactionType = TransactionType.SELF_TRANSFER,
                accountType = accountType,
                paymentMethod = paymentMethod,
                purchaseChannel = PurchaseChannel.NOT_APPLICABLE,
                merchantDisplayName = label,
                merchantType = MerchantType.BANK,
                categoryId = null, // Explicit rule: NEVER assign spending category to self transfers!
                subcategoryId = null,
                counterpartyAccount = counterparty,
                confidenceDelta = 0.15f,
                reviewReason = null
            )
        }

        // 4. ATM cash withdrawal
        if (atmRegex.containsMatchIn(lower) && isDebit) {
            return ClassificationResult(
                transactionType = TransactionType.CASH_WITHDRAWAL,
                accountType = if (accountType == AccountType.UNKNOWN) AccountType.SAVINGS_ACCOUNT else accountType,
                paymentMethod = PaymentMethod.DEBIT_CARD,
                purchaseChannel = PurchaseChannel.CASH,
                merchantDisplayName = if (bankLabel.isNotBlank()) "$bankLabel ATM Withdrawal" else "ATM Cash Withdrawal",
                merchantType = MerchantType.BANK,
                categoryId = null,
                subcategoryId = null,
                counterpartyAccount = "Cash",
                confidenceDelta = 0.12f,
                reviewReason = null
            )
        }

        // 5. Refund / Cashback
        if (refundRegex.containsMatchIn(lower) && (isCredit || !isDebit)) {
            val hint = matchCatalog(matchHaystack)
            return ClassificationResult(
                transactionType = TransactionType.REFUND,
                accountType = accountType,
                paymentMethod = paymentMethod,
                purchaseChannel = hint?.defaultChannel ?: PurchaseChannel.ONLINE,
                merchantDisplayName = cleanExtracted.ifBlank { hint?.canonicalName ?: "Refund" },
                merchantType = hint?.merchantType ?: MerchantType.UNKNOWN,
                categoryId = hint?.categoryId,
                subcategoryId = hint?.subcategoryId,
                counterpartyAccount = "",
                confidenceDelta = 0.08f,
                reviewReason = null
            )
        }

        // 6. Bank charges / Fees / Penalties
        if (feeRegex.containsMatchIn(lower) && isDebit) {
            return ClassificationResult(
                transactionType = TransactionType.FEE,
                accountType = accountType,
                paymentMethod = paymentMethod,
                purchaseChannel = PurchaseChannel.NOT_APPLICABLE,
                merchantDisplayName = cleanExtracted.ifBlank { if (bankLabel.isNotBlank()) "$bankLabel Charge" else "Bank Fee" },
                merchantType = MerchantType.BANK,
                categoryId = "cat_financial",
                subcategoryId = "sub_bank_fees",
                counterpartyAccount = "",
                confidenceDelta = 0.10f,
                reviewReason = null
            )
        }

        // 7. Investments / Gold / Mutual Fund SIP / FD / RD / Brokerage
        if (investmentRegex.containsMatchIn(matchHaystack) && isDebit) {
            val isGold = matchHaystack.contains("gold") || matchHaystack.contains("jar ") ||
                matchHaystack.contains("gullak") || matchHaystack.contains("safegold") ||
                matchHaystack.contains("mmtc") || matchHaystack.contains("augmont") || matchHaystack.contains("bullion")
            val display = when {
                matchHaystack.contains("safegold") || matchHaystack.contains("safe gold") -> "SafeGold"
                matchHaystack.contains("gullak") -> "Gullak Gold"
                matchHaystack.contains("jar ") -> "Jar Gold"
                matchHaystack.contains("mmtc") -> "MMTC-PAMP Gold"
                isGold -> cleanExtracted.ifBlank { "Gold Investment" }
                matchHaystack.contains("zerodha") || matchHaystack.contains("coin") -> "Zerodha"
                matchHaystack.contains("groww") -> "Groww"
                matchHaystack.contains("upstox") -> "Upstox"
                matchHaystack.contains("kuvera") -> "Kuvera"
                matchHaystack.contains("angel") -> "Angel One"
                matchHaystack.contains("ppf") -> "PPF Deposit"
                matchHaystack.contains("nps") -> "NPS Contribution"
                matchHaystack.contains("fixed deposit") || matchHaystack.contains("fd booked") -> "Fixed Deposit"
                matchHaystack.contains("margadarsi") || matchHaystack.contains("chit") -> cleanExtracted.ifBlank { "Chit Fund" }
                matchHaystack.contains("sip") -> cleanExtracted.ifBlank { "Mutual Fund SIP" }
                else -> cleanExtracted.ifBlank { "Investment" }
            }
            return ClassificationResult(
                transactionType = TransactionType.INVESTMENT,
                accountType = if (accountType == AccountType.UNKNOWN) AccountType.SAVINGS_ACCOUNT else accountType,
                paymentMethod = paymentMethod,
                purchaseChannel = PurchaseChannel.ONLINE,
                merchantDisplayName = display,
                merchantType = MerchantType.BROKERAGE,
                categoryId = "cat_gold",
                subcategoryId = if (isGold) "sub_gold_jewellery" else "sub_mf_sip",
                counterpartyAccount = display,
                confidenceDelta = 0.14f,
                reviewReason = null
            )
        }

        // 8. Salary / Interest / Dividends
        if (isCredit && salaryRegex.containsMatchIn(lower)) {
            val isInterest = lower.contains("interest") || lower.contains("int.pd") || lower.contains("sb int")
            val isDividend = lower.contains("dividend")
            val name = when {
                isInterest -> if (bankLabel.isNotBlank()) "$bankLabel Interest" else "Bank Interest"
                isDividend -> cleanExtracted.ifBlank { "Dividend Credit" }
                else -> cleanExtracted.ifBlank { "Salary Credit" }
            }
            return ClassificationResult(
                transactionType = TransactionType.INCOME,
                accountType = if (accountType == AccountType.UNKNOWN) AccountType.SAVINGS_ACCOUNT else accountType,
                paymentMethod = PaymentMethod.BANK_TRANSFER,
                purchaseChannel = PurchaseChannel.NOT_APPLICABLE,
                merchantDisplayName = name,
                merchantType = if (isInterest) MerchantType.BANK else MerchantType.EMPLOYER,
                categoryId = "cat_income",
                subcategoryId = if (!isInterest && !isDividend) "sub_salary" else null,
                counterpartyAccount = "",
                confidenceDelta = 0.15f,
                reviewReason = null
            )
        }

        // 9. Match known India & Hyderabad merchant/keyword catalog (strong P2M spend signal)
        val catalogHit = matchCatalog(matchHaystack)
        if (catalogHit != null && !isCredit) {
            val channel = when {
                lower.contains("pos ") || lower.contains("swipe") || lower.contains("instore") -> PurchaseChannel.OFFLINE
                lower.contains("online") || lower.contains("ecom") || lower.contains("app") -> PurchaseChannel.ONLINE
                else -> catalogHit.defaultChannel
            }
            val genericLabels = setOf(
                "Gold & Jewellery", "Chicken & Meat", "Vegetables & Fruits", "Milk & Dairy",
                "Supermarket", "Kirana & Provisions", "Pharmacy", "Labs & Diagnostics",
                "Hospital & Health", "Bakery & Chai", "Dining & Food", "Clothing & Retail",
                "Electronics Store", "Home & Living", "Transport", "Fuel & Vehicle",
                "Airlines", "Travel Booking", "Mobile Recharge", "Broadband & WiFi",
                "Electricity Bill", "Water Bill", "Gas & LPG", "DTH & Cable TV",
                "Municipal / Property Tax", "FASTag & Toll", "Landline Bill",
                "Health Insurance", "Life Insurance", "Vehicle Insurance", "Insurance",
                "Home Loan EMI", "Vehicle Loan EMI", "Personal Loan EMI", "EMI / Installment",
                "Tax / Govt Payment", "Subscription", "Movies & Events", "Personal Care",
                "Housing / Rent", "Education", "Family & Charity"
            )
            val display = if (cleanExtracted.length in 3..32 && (bankLabel.isBlank() || !cleanExtracted.contains(bankLabel, ignoreCase = true))) {
                if (catalogHit.canonicalName in genericLabels) cleanExtracted else catalogHit.canonicalName
            } else {
                catalogHit.canonicalName
            }
            return ClassificationResult(
                transactionType = TransactionType.EXPENSE,
                accountType = accountType,
                paymentMethod = paymentMethod,
                purchaseChannel = channel,
                merchantDisplayName = display,
                merchantType = catalogHit.merchantType,
                categoryId = catalogHit.categoryId,
                subcategoryId = catalogHit.subcategoryId,
                counterpartyAccount = "",
                confidenceDelta = 0.14f,
                reviewReason = null
            )
        }

        // 10. Person-to-Person bank transfer (UPI/P2A, IMPS/NEFT/RTGS without merchant keyword)
        val isP2pTransfer = isDebit && (
            upiP2aRegex.containsMatchIn(lower) ||
                (bankTransferRailRegex.containsMatchIn(lower) && !upiP2mRegex.containsMatchIn(lower) && catalogHit == null)
            )
        if (isP2pTransfer && !isCredit) {
            val payee = cleanExtracted.ifBlank { "Bank Transfer" }
            val channel = PurchaseChannel.NOT_APPLICABLE
            val needsReview = cleanExtracted.isBlank() || looksLikePersonalTransfer(lower, payee)
            return ClassificationResult(
                transactionType = TransactionType.TRANSFER,
                accountType = if (accountType == AccountType.UNKNOWN) AccountType.SAVINGS_ACCOUNT else accountType,
                paymentMethod = if (paymentMethod == PaymentMethod.UNKNOWN) PaymentMethod.BANK_TRANSFER else paymentMethod,
                purchaseChannel = channel,
                merchantDisplayName = payee,
                merchantType = MerchantType.INDIVIDUAL,
                categoryId = null, // Do NOT guess a fake spending category for P2P transfer!
                subcategoryId = null,
                counterpartyAccount = payee,
                confidenceDelta = -0.04f,
                reviewReason = if (needsReview) "Transfer detected — mark as Self Transfer or Expense if needed" else null
            )
        }

        // 11. Generic Credit (Income vs possible Self Transfer inbound)
        if (isCredit && !isDebit) {
            val isGenericTransferIn = upiP2aRegex.containsMatchIn(lower) || bankTransferRailRegex.containsMatchIn(lower)
            return ClassificationResult(
                transactionType = if (isGenericTransferIn) TransactionType.INCOME else TransactionType.INCOME,
                accountType = if (accountType == AccountType.UNKNOWN) AccountType.SAVINGS_ACCOUNT else accountType,
                paymentMethod = paymentMethod,
                purchaseChannel = PurchaseChannel.NOT_APPLICABLE,
                merchantDisplayName = cleanExtracted.ifBlank { bankLabel.ifBlank { "Credit Received" } },
                merchantType = if (isGenericTransferIn) MerchantType.INDIVIDUAL else MerchantType.UNKNOWN,
                categoryId = "cat_income",
                subcategoryId = null,
                counterpartyAccount = "",
                confidenceDelta = if (isGenericTransferIn) -0.06f else 0.02f,
                reviewReason = if (isGenericTransferIn) "Credit received — confirm if Income or Self Transfer" else null
            )
        }

        // 12. Unknown / Unclear Debit — DO NOT silently dump into Miscellaneous!
        // Leave categoryId = null and wait cleanly for the user's input.
        if (isDebit) {
            val isGateway = gatewayNoiseRegex.containsMatchIn(cleanExtracted) ||
                lower.contains("razorpay") || lower.contains("payu") || lower.contains("cashfree") || lower.contains("ccavenue")
            val channel = when {
                lower.contains("pos ") || lower.contains("swipe") || lower.contains("store") -> PurchaseChannel.OFFLINE
                lower.contains("online") || lower.contains("ecom") || upiP2mRegex.containsMatchIn(lower) || upiSignalRegex.containsMatchIn(lower) -> PurchaseChannel.ONLINE
                else -> PurchaseChannel.UNKNOWN
            }
            val display = cleanExtracted.ifBlank {
                if (accountType == AccountType.CREDIT_CARD) "${bankLabel.ifBlank { "Credit Card" }} Spend"
                else bankLabel.ifBlank { "Unknown Merchant" }
            }
            val reviewMsg = when {
                isGateway -> "Payment gateway — tap to choose category"
                cleanExtracted.isBlank() -> "Merchant unclear — tap to choose category"
                else -> "Unclear — tap to choose category"
            }
            return ClassificationResult(
                transactionType = TransactionType.EXPENSE,
                accountType = accountType,
                paymentMethod = paymentMethod,
                purchaseChannel = channel,
                merchantDisplayName = display,
                merchantType = MerchantType.UNKNOWN,
                categoryId = null,
                subcategoryId = null,
                counterpartyAccount = "",
                confidenceDelta = -0.26f,
                reviewReason = reviewMsg
            )
        }

        // Fallback
        return ClassificationResult(
            transactionType = TransactionType.OTHER,
            accountType = accountType,
            paymentMethod = paymentMethod,
            purchaseChannel = PurchaseChannel.UNKNOWN,
            merchantDisplayName = cleanExtracted.ifBlank { bankLabel.ifBlank { "Unknown" } },
            merchantType = MerchantType.UNKNOWN,
            categoryId = null,
            subcategoryId = null,
            counterpartyAccount = "",
            confidenceDelta = -0.25f,
            reviewReason = "Unclear transaction type — please verify"
        )
    }

    /**
     * Checks whether two transactions are opposite legs (debit & credit) of the SAME self-transfer
     * or credit-card bill payment between two distinct user accounts.
     *
     * Fixes real-world Indian SMS mismatches:
     *  - Normalizes account identity via [AccountSummaryEngine.canonicalKey] so
     *    "HDFC ••4821" and "HDFC Bank A/c ••4821" are recognized as the SAME account (not paired),
     *    while "HDFC ••4821" and "ICICI ••3344" are recognized as DISTINCT accounts (paired!).
     *  - Allows ±24 hours for NEFT/IMPS batch delays & delayed SMS arrival (or ±7 days if UTR/Ref matches).
     *  - Never pairs identical accounts (prevents misclassifying merchant refunds as self-transfers).
     */
    fun isSelfTransferPair(
        debitTxn: com.example.data.db.TransactionEntity,
        creditTxn: com.example.data.db.TransactionEntity,
        debitRefs: Set<String>,
        creditRefs: Set<String>
    ): Boolean {
        if (debitTxn.id == creditTxn.id) return false
        if (debitTxn.amountMinorUnits != creditTxn.amountMinorUnits) return false
        if (debitTxn.currencyCode != creditTxn.currencyCode) return false
        if (debitTxn.isDeleted || creditTxn.isDeleted) return false

        val debitType = runCatching { TransactionType.valueOf(debitTxn.transactionType) }.getOrNull() ?: return false
        val creditType = runCatching { TransactionType.valueOf(creditTxn.transactionType) }.getOrNull() ?: return false

        val validDebitLeg = debitType in setOf(
            TransactionType.EXPENSE,
            TransactionType.TRANSFER,
            TransactionType.SELF_TRANSFER,
            TransactionType.CARD_BILL_PAYMENT
        )
        val validCreditLeg = creditType in setOf(
            TransactionType.INCOME,
            TransactionType.TRANSFER,
            TransactionType.SELF_TRANSFER,
            TransactionType.CARD_BILL_PAYMENT
        )
        if (!validDebitLeg || !validCreditLeg) return false

        // Reject pairing two already-known same-direction items
        if (debitType == TransactionType.EXPENSE && creditType == TransactionType.EXPENSE) return false
        if (debitType == TransactionType.INCOME && creditType == TransactionType.INCOME) return false

        // Normalize account identity so formatting differences don't break matching
        val keyA = AccountSummaryEngine.canonicalKey(debitTxn)
        val keyB = AccountSummaryEngine.canonicalKey(creditTxn)
        val isUnspecifiedA = keyA.startsWith("unspecified_")
        val isUnspecifiedB = keyB.startsWith("unspecified_")

        // Same canonical account = reversal/refund, NOT a self-transfer between two accounts
        if (keyA == keyB) return false

        // Check shared UTR / Ref number first (near-certain proof within ±7 days)
        val sharedRef = debitRefs.isNotEmpty() && creditRefs.isNotEmpty() &&
            debitRefs.any { r -> r.length >= 6 && creditRefs.any { cr -> cr.equals(r, ignoreCase = true) } }
        val timeDiffMs = kotlin.math.abs(debitTxn.transactionAt - creditTxn.transactionAt)
        if (sharedRef) {
            return timeDiffMs <= 7L * 86_400_000L
        }

        // Without a shared reference, require both legs to identify their accounts
        if (isUnspecifiedA || isUnspecifiedB) return false

        // Avoid pairing if both share the exact same last-4 digits AND neither is a distinct bank
        val last4A = Regex("""(\d{3,4})$""").find(debitTxn.accountLabel.trim())?.groupValues?.getOrNull(1)
        val last4B = Regex("""(\d{3,4})$""").find(creditTxn.accountLabel.trim())?.groupValues?.getOrNull(1)
        if (last4A != null && last4A == last4B && debitTxn.accountType == creditTxn.accountType) {
            return false
        }

        // Also disallow matching a salary credit with a random expense of the exact same amount
        val creditLooksLikeSalary = creditTxn.subcategoryId == "sub_salary" ||
            creditTxn.merchantDisplayName.contains("salary", ignoreCase = true)
        if (creditLooksLikeSalary) return false

        // Real-world NEFT/IMPS/SMS delays routinely span hours or cross midnight: allow ±24 hours
        return timeDiffMs <= 24L * 3_600_000L
    }

    private fun matchCatalog(haystack: String): MerchantRuleHint? {
        return merchantCatalog.firstOrNull { hint ->
            hint.tokens.any { token -> matchesToken(haystack, token) }
        }
    }

    /**
     * Uses strict word boundaries for short tokens (<= 4 chars or single words) so
     * e.g. "vi" never matches "service", "dr" never matches "address", and "pg" never matches "upgrade".
     */
    private fun matchesToken(haystack: String, rawToken: String): Boolean {
        val token = rawToken.trim().lowercase(Locale.ROOT)
        if (token.isEmpty()) return false
        return if (token.length <= 5 && !token.contains(' ')) {
            val pattern = Regex("""(?<![a-z0-9])${Regex.escape(token)}(?![a-z0-9])""")
            pattern.containsMatchIn(haystack)
        } else {
            haystack.contains(token)
        }
    }

    private fun extractCounterpartyCard(body: String, fallbackBank: String): String {
        val lower = body.lowercase(Locale.ROOT)
        val bank = bankWords.firstOrNull { b ->
            Regex("""\b${Regex.escape(b)}\b""", RegexOption.IGNORE_CASE).containsMatchIn(body)
        }?.let { token ->
            when (token) {
                "HDFC" -> "HDFC"
                "ICICI" -> "ICICI"
                "SBI" -> "SBI"
                "AXIS" -> "Axis"
                "KOTAK" -> "Kotak"
                "IDFC" -> "IDFC"
                "AMEX" -> "Amex"
                "ONECARD" -> "OneCard"
                else -> token.lowercase(Locale.ROOT).replaceFirstChar { it.titlecase(Locale.ROOT) }
            }
        } ?: fallbackBank.replace(" Bank", "")

        val cardLast4 = Regex("""card\s*(?:ending|no\.?|xx+|x|\*)*\s*(\d{4})""", RegexOption.IGNORE_CASE)
            .find(body)?.groupValues?.getOrNull(1)

        return when {
            bank.isNotBlank() && cardLast4 != null -> "$bank Card ••$cardLast4"
            cardLast4 != null -> "Card ••$cardLast4"
            lower.contains("credit card") && bank.isNotBlank() -> "$bank Card"
            else -> ""
        }
    }

    private fun looksLikePersonalTransfer(lowerBody: String, payee: String): Boolean {
        if (lowerBody.contains("upi/p2a")) return true
        val words = payee.trim().split(" ").filter { it.isNotBlank() }
        return words.size in 1..3 && words.all { it.all(Char::isLetter) }
    }
}
