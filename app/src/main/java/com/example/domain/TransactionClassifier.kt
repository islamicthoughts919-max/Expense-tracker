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
        """\b(add(?:ed)?\s+money|wallet\s+(?:load|top[\s-]?up|recharge)|loaded\s+(?:to|into)\s+(?:paytm|amazon\s+pay|phonepe|mobikwik|fastag|wallet)|fastag\s+recharge)\b""",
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
        """\b(zerodha|groww|upstox|kuvera|coin\s+by\s+zerodha|angel\s*one|icici\s*direct|hdfc\s*sec|mutual\s*fund|sip\b|nifty|ppf\b|nps\b|epf\b|fixed\s+deposit|fd\s+booked|rd\s+instal|recurring\s+deposit|sovereign\s+gold|sgb|smallcase|et\s*money|indmoney|iccl|bse\s*starmf|nse\s*mf|clearing\s*corp)\b""",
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
        // Food Delivery & Dining
        MerchantRuleHint(listOf("swiggy", "bundl"), "Swiggy", "cat_food", "sub_food_delivery", MerchantType.FOOD_DELIVERY, PurchaseChannel.ONLINE),
        MerchantRuleHint(listOf("zomato", "eternal"), "Zomato", "cat_food", "sub_food_delivery", MerchantType.FOOD_DELIVERY, PurchaseChannel.ONLINE),
        MerchantRuleHint(listOf("eatsure", "faasos", "behrouz", "dominos", "pizza hut", "kfc", "mcdonald", "burger king", "subway"), "Dining Order", "cat_food", "sub_restaurants", MerchantType.RESTAURANT, PurchaseChannel.ONLINE),
        MerchantRuleHint(listOf("starbucks", "third wave", "blue tokai", "chaayos", "cafe coffee day", "ccd"), "Cafe", "cat_food", "sub_cafes", MerchantType.RESTAURANT, PurchaseChannel.OFFLINE),
        // Groceries & Quick Commerce
        MerchantRuleHint(listOf("blinkit", "grofers"), "Blinkit", "cat_groceries", "sub_supermarket", MerchantType.SUPERMARKET, PurchaseChannel.ONLINE),
        MerchantRuleHint(listOf("zepto", "kiranakart"), "Zepto", "cat_groceries", "sub_supermarket", MerchantType.SUPERMARKET, PurchaseChannel.ONLINE),
        MerchantRuleHint(listOf("instamart"), "Swiggy Instamart", "cat_groceries", "sub_supermarket", MerchantType.SUPERMARKET, PurchaseChannel.ONLINE),
        MerchantRuleHint(listOf("bigbasket", "bbdaily", "bbnow"), "BigBasket", "cat_groceries", "sub_supermarket", MerchantType.SUPERMARKET, PurchaseChannel.ONLINE),
        MerchantRuleHint(listOf("dmart", "d-mart", "avenue supermarts"), "D-Mart", "cat_groceries", "sub_supermarket", MerchantType.SUPERMARKET, PurchaseChannel.OFFLINE),
        MerchantRuleHint(listOf("reliance smart", "smart bazaar", "jiomart", "more retail", "ratnadeep", "spar hyper"), "Supermarket", "cat_groceries", "sub_supermarket", MerchantType.SUPERMARKET, PurchaseChannel.OFFLINE),
        // Marketplaces & Retail Shopping
        MerchantRuleHint(listOf("amazon", "amzn"), "Amazon", "cat_shopping", null, MerchantType.MARKETPLACE, PurchaseChannel.ONLINE),
        MerchantRuleHint(listOf("flipkart", "fkrt"), "Flipkart", "cat_shopping", null, MerchantType.MARKETPLACE, PurchaseChannel.ONLINE),
        MerchantRuleHint(listOf("myntra"), "Myntra", "cat_shopping", "sub_clothing", MerchantType.MARKETPLACE, PurchaseChannel.ONLINE),
        MerchantRuleHint(listOf("ajio", "zudio", "westside", "uniqlo", "h&m", "zara", "pantaloons", "nykaa", "meesho"), "Retail Shopping", "cat_shopping", "sub_clothing", MerchantType.MARKETPLACE, PurchaseChannel.ONLINE),
        MerchantRuleHint(listOf("croma", "reliance digital", "vijay sales", "apple store"), "Electronics Store", "cat_shopping", "sub_electronics", MerchantType.STORE, PurchaseChannel.ONLINE),
        MerchantRuleHint(listOf("ikea", "urban ladder", "pepperfry", "home centre"), "Home & Living", "cat_shopping", "sub_household", MerchantType.STORE, PurchaseChannel.ONLINE),
        // Transport & Fuel
        MerchantRuleHint(listOf("uber"), "Uber", "cat_transport", "sub_cab", MerchantType.TRANSPORT_PROVIDER, PurchaseChannel.ONLINE),
        MerchantRuleHint(listOf("ola cabs", "ani tech", "olacabs"), "Ola", "cat_transport", "sub_cab", MerchantType.TRANSPORT_PROVIDER, PurchaseChannel.ONLINE),
        MerchantRuleHint(listOf("rapido", "namma yatri", "blusmart"), "Cab / Auto", "cat_transport", "sub_cab", MerchantType.TRANSPORT_PROVIDER, PurchaseChannel.ONLINE),
        MerchantRuleHint(listOf("hpcl", "hindustan petroleum", "bpcl", "bharat petroleum", "iocl", "indian oil", "shell india", "petrol", "fuel", "nayara"), "Fuel Station", "cat_transport", "sub_fuel", MerchantType.FUEL_STATION, PurchaseChannel.OFFLINE),
        // Travel
        MerchantRuleHint(listOf("irctc", "rail"), "IRCTC", "cat_travel", null, MerchantType.TRANSPORT_PROVIDER, PurchaseChannel.ONLINE),
        MerchantRuleHint(listOf("indigo", "interglobe", "air india", "vistara", "akasa", "spicejet"), "Airlines", "cat_travel", null, MerchantType.TRANSPORT_PROVIDER, PurchaseChannel.ONLINE),
        MerchantRuleHint(listOf("makemytrip", "mmt", "goibibo", "cleartrip", "ixigo", "easemytrip", "redbus", "abhibus", "airbnb", "booking.com"), "Travel Booking", "cat_travel", null, MerchantType.MARKETPLACE, PurchaseChannel.ONLINE),
        // Bills & Utilities
        MerchantRuleHint(listOf("airtel", "bharti airtel"), "Airtel", "cat_bills", "sub_internet", MerchantType.UTILITY_PROVIDER, PurchaseChannel.ONLINE),
        MerchantRuleHint(listOf("jio", "reliance jio", "jiofiber"), "Jio", "cat_bills", "sub_internet", MerchantType.UTILITY_PROVIDER, PurchaseChannel.ONLINE),
        MerchantRuleHint(listOf("vodafone", "vi prepaid", "vi postpaid", "act fibernet", "hathway", "bsnl", "excitel"), "Telecom / Broadband", "cat_bills", "sub_internet", MerchantType.UTILITY_PROVIDER, PurchaseChannel.ONLINE),
        MerchantRuleHint(listOf("bescom", "tata power", "adani electricity", "mahavitaran", "msedcl", "tsspdcl", "tgnpdcl", "bses", "cesc", "tneb", "uppcl", "electricity", "power bill", "indane", "bharatgas", "hp gas", "mahanagar gas", "igl "), "Utility Bill", "cat_bills", "sub_electricity", MerchantType.UTILITY_PROVIDER, PurchaseChannel.ONLINE),
        // Subscriptions & Entertainment
        MerchantRuleHint(listOf("netflix"), "Netflix", "cat_entertainment", "sub_subscriptions", MerchantType.SUBSCRIPTION, PurchaseChannel.ONLINE),
        MerchantRuleHint(listOf("spotify"), "Spotify", "cat_entertainment", "sub_subscriptions", MerchantType.SUBSCRIPTION, PurchaseChannel.ONLINE),
        MerchantRuleHint(listOf("youtube", "google *youtube", "google play", "apple.com/bill", "icloud", "disney", "hotstar", "jiohotstar", "prime video", "sony liv", "zee5", "chatgpt", "openai"), "Subscription", "cat_entertainment", "sub_subscriptions", MerchantType.SUBSCRIPTION, PurchaseChannel.ONLINE),
        MerchantRuleHint(listOf("bookmyshow", "pvr", "inox", "district"), "Movies & Events", "cat_entertainment", null, MerchantType.SUBSCRIPTION, PurchaseChannel.ONLINE),
        // Health & Medical
        MerchantRuleHint(listOf("apollo", "medplus", "1mg", "pharmeasy", "netmeds", "pharmacy", "medical", "chemist"), "Pharmacy", "cat_health", "sub_pharmacy", MerchantType.PHARMACY, PurchaseChannel.OFFLINE),
        MerchantRuleHint(listOf("practo", "manipal", "fortis", "max hospital", "narayana", "cloudnine", "dr lal", "thyrocare", "hospital", "clinic", "diagnostic"), "Healthcare", "cat_health", null, MerchantType.PHARMACY, PurchaseChannel.OFFLINE),
        // Housing & Rent
        MerchantRuleHint(listOf("nobroker", "mygate", "magicbricks", "rent", "maintenance", "society"), "Housing / Rent", "cat_housing", null, MerchantType.UTILITY_PROVIDER, PurchaseChannel.ONLINE),
        // Education
        MerchantRuleHint(listOf("coursera", "udemy", "byju", "unacademy", "school fee", "tuition", "college", "university"), "Education", "cat_education", null, MerchantType.EDUCATION, PurchaseChannel.ONLINE)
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
                hasDistinctFromTo -> "A/c ••${fromToMatch!!.groupValues[2]}"
                addMoneyWalletRegex.containsMatchIn(lower) -> "Wallet"
                else -> "Own Account"
            }
            val label = when {
                addMoneyWalletRegex.containsMatchIn(lower) -> "Wallet Top-up (Self)"
                hasDistinctFromTo -> "Self Transfer • → ••${fromToMatch!!.groupValues[2]}"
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

        // 7. Investments / Mutual Fund SIP / FD / RD / Brokerage
        if (investmentRegex.containsMatchIn(matchHaystack) && isDebit) {
            val display = when {
                matchHaystack.contains("zerodha") || matchHaystack.contains("coin") -> "Zerodha"
                matchHaystack.contains("groww") -> "Groww"
                matchHaystack.contains("upstox") -> "Upstox"
                matchHaystack.contains("kuvera") -> "Kuvera"
                matchHaystack.contains("angel") -> "Angel One"
                matchHaystack.contains("ppf") -> "PPF Deposit"
                matchHaystack.contains("nps") -> "NPS Contribution"
                matchHaystack.contains("fixed deposit") || matchHaystack.contains("fd booked") -> "Fixed Deposit"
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
                categoryId = "cat_financial",
                subcategoryId = null,
                counterpartyAccount = display,
                confidenceDelta = 0.12f,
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

        // 9. Match known Indian merchant catalog (strong P2M spend signal)
        val catalogHit = matchCatalog(matchHaystack)
        if (catalogHit != null && !isCredit) {
            val channel = when {
                lower.contains("pos ") || lower.contains("swipe") || lower.contains("instore") -> PurchaseChannel.OFFLINE
                lower.contains("online") || lower.contains("ecom") || lower.contains("app") -> PurchaseChannel.ONLINE
                else -> catalogHit.defaultChannel
            }
            val display = if (cleanExtracted.length in 3..28 && !cleanExtracted.contains(bankLabel, ignoreCase = true)) {
                if (catalogHit.canonicalName in setOf("Dining Order", "Cafe", "Supermarket", "Retail Shopping", "Electronics Store", "Home & Living", "Cab / Auto", "Fuel Station", "Airlines", "Travel Booking", "Telecom / Broadband", "Utility Bill", "Subscription", "Movies & Events", "Pharmacy", "Healthcare", "Housing / Rent", "Education")) {
                    cleanExtracted
                } else {
                    catalogHit.canonicalName
                }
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
                confidenceDelta = 0.12f,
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

        // 12. Standard Debit / Expense (Credit card spend, UPI P2M, POS, generic debit)
        if (isDebit) {
            val isGateway = gatewayNoiseRegex.containsMatchIn(cleanExtracted) ||
                lower.contains("razorpay") || lower.contains("payu") || lower.contains("cashfree") || lower.contains("ccavenue")
            val channel = when {
                lower.contains("pos ") || lower.contains("swipe") || lower.contains("store") -> PurchaseChannel.OFFLINE
                lower.contains("online") || lower.contains("ecom") || upiP2mRegex.containsMatchIn(lower) || upiSignalRegex.containsMatchIn(lower) -> PurchaseChannel.ONLINE
                accountType == AccountType.CREDIT_CARD -> PurchaseChannel.UNKNOWN
                else -> PurchaseChannel.UNKNOWN
            }
            val display = cleanExtracted.ifBlank {
                if (accountType == AccountType.CREDIT_CARD) "${bankLabel.ifBlank { "Credit Card" }} Spend"
                else bankLabel.ifBlank { "Unknown Merchant" }
            }
            val reviewMsg = when {
                isGateway -> "Payment gateway payee — please assign the real category"
                cleanExtracted.isBlank() -> "Merchant not clear in SMS — please review"
                else -> null
            }
            return ClassificationResult(
                transactionType = TransactionType.EXPENSE,
                accountType = accountType,
                paymentMethod = paymentMethod,
                purchaseChannel = channel,
                merchantDisplayName = display,
                merchantType = MerchantType.UNKNOWN,
                categoryId = "cat_misc",
                subcategoryId = null,
                counterpartyAccount = "",
                confidenceDelta = if (isGateway || cleanExtracted.isBlank()) -0.22f else 0.02f,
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
     * between two distinct user accounts.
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

        val validDebitLeg = debitType in setOf(TransactionType.EXPENSE, TransactionType.TRANSFER, TransactionType.SELF_TRANSFER, TransactionType.CARD_BILL_PAYMENT)
        val validCreditLeg = creditType in setOf(TransactionType.INCOME, TransactionType.TRANSFER, TransactionType.SELF_TRANSFER, TransactionType.CARD_BILL_PAYMENT)
        if (!validDebitLeg || !validCreditLeg) return false

        // Must be from two DIFFERENT accounts (otherwise same-account reversal/refund!)
        val accA = debitTxn.accountLabel.trim().lowercase(Locale.ROOT)
        val accB = creditTxn.accountLabel.trim().lowercase(Locale.ROOT)
        if (accA.isBlank() || accB.isBlank() || accA == accB) return false

        // Matching UTR/Ref across opposite legs is near-certain proof
        val sharedRef = debitRefs.isNotEmpty() && creditRefs.isNotEmpty() &&
            debitRefs.any { r -> r.length >= 6 && r in creditRefs }
        if (sharedRef) return true

        // Otherwise require tight time window (±2 hours)
        val timeDiffMs = kotlin.math.abs(debitTxn.transactionAt - creditTxn.transactionAt)
        return timeDiffMs <= 2L * 3_600_000L
    }

    private fun matchCatalog(haystack: String): MerchantRuleHint? {
        return merchantCatalog.firstOrNull { hint ->
            hint.tokens.any { token -> haystack.contains(token) }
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
