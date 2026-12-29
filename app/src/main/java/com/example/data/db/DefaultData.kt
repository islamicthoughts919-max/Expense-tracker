package com.example.data.db

import com.example.data.model.AccountType
import com.example.data.model.ChangeOrigin
import com.example.data.model.MerchantType
import com.example.data.model.PaymentMethod
import com.example.data.model.PurchaseChannel
import com.example.data.model.ReviewStatus
import com.example.data.model.SourceType
import com.example.data.model.SyncStatus
import com.example.data.model.TransactionType
import java.util.Calendar

object DefaultData {

    fun defaultCategories(): List<CategoryEntity> = listOf(
        // Top-level categories
        CategoryEntity("cat_food", "Food & Dining", null, "restaurant", "coral", 1, false, true),
        CategoryEntity("cat_groceries", "Groceries", null, "shopping_basket", "emerald", 2, false, true),
        CategoryEntity("cat_shopping", "Shopping", null, "shopping_bag", "violet", 3, false, true),
        CategoryEntity("cat_transport", "Transport", null, "directions_car", "cobalt", 4, false, true),
        CategoryEntity("cat_bills", "Bills & Utilities", null, "receipt_long", "amber", 5, false, true),
        CategoryEntity("cat_housing", "Housing", null, "home", "teal", 6, false, true),
        CategoryEntity("cat_health", "Health & Medical", null, "local_hospital", "rose", 7, false, true),
        CategoryEntity("cat_insurance", "Insurance", null, "shield", "cyan", 8, false, true),
        CategoryEntity("cat_education", "Education", null, "school", "indigo", 9, false, true),
        CategoryEntity("cat_entertainment", "Entertainment", null, "movie", "pink", 10, false, true),
        CategoryEntity("cat_travel", "Travel", null, "flight", "cyan", 11, false, true),
        CategoryEntity("cat_personal", "Personal Care", null, "spa", "lime", 12, false, true),
        CategoryEntity("cat_family", "Family & Personal", null, "groups", "orange", 13, false, true),
        CategoryEntity("cat_financial", "Loans, EMIs & Fees", null, "account_balance", "slate", 14, false, true),
        CategoryEntity("cat_gold", "Gold & Investments", null, "diamond", "amber", 15, false, true),
        CategoryEntity("cat_income", "Income", null, "trending_up", "emerald", 16, false, true),
        CategoryEntity("cat_misc", "Miscellaneous", null, "category", "slate", 17, false, true),
        // Subcategories
        CategoryEntity("sub_food_delivery", "Food Delivery", "cat_food", "delivery_dining", "coral", 1, false, true),
        CategoryEntity("sub_restaurants", "Restaurants", "cat_food", "restaurant", "coral", 2, false, true),
        CategoryEntity("sub_cafes", "Cafes & Snacks", "cat_food", "local_cafe", "coral", 3, false, true),
        CategoryEntity("sub_bakery", "Bakery & Chai", "cat_food", "bakery_dining", "coral", 4, false, true),
        CategoryEntity("sub_supermarket", "Supermarket", "cat_groceries", "store", "emerald", 1, false, true),
        CategoryEntity("sub_vegetables", "Vegetables & Fruits", "cat_groceries", "eco", "emerald", 2, false, true),
        CategoryEntity("sub_meat", "Chicken, Meat & Fish", "cat_groceries", "set_meal", "emerald", 3, false, true),
        CategoryEntity("sub_dairy", "Milk & Dairy", "cat_groceries", "water_drop", "emerald", 4, false, true),
        CategoryEntity("sub_kirana", "Kirana & Provisions", "cat_groceries", "shopping_basket", "emerald", 5, false, true),
        CategoryEntity("sub_electronics", "Electronics", "cat_shopping", "devices", "violet", 1, false, true),
        CategoryEntity("sub_clothing", "Clothing", "cat_shopping", "checkroom", "violet", 2, false, true),
        CategoryEntity("sub_household", "Household", "cat_shopping", "chair", "violet", 3, false, true),
        CategoryEntity("sub_fuel", "Fuel", "cat_transport", "local_gas_station", "cobalt", 1, false, true),
        CategoryEntity("sub_cab", "Cab & Auto", "cat_transport", "local_taxi", "cobalt", 2, false, true),
        // Full Utility Subcategories
        CategoryEntity("sub_electricity", "Electricity", "cat_bills", "bolt", "amber", 1, false, true),
        CategoryEntity("sub_water", "Water Bill", "cat_bills", "water_drop", "cyan", 2, false, true),
        CategoryEntity("sub_gas", "Gas & LPG Cylinder", "cat_bills", "local_fire_department", "orange", 3, false, true),
        CategoryEntity("sub_internet", "Broadband & WiFi", "cat_bills", "wifi", "amber", 4, false, true),
        CategoryEntity("sub_mobile", "Mobile Recharge", "cat_bills", "smartphone", "amber", 5, false, true),
        CategoryEntity("sub_dth", "DTH & Cable TV", "cat_bills", "tv", "amber", 6, false, true),
        CategoryEntity("sub_municipal", "Municipal & Property Tax", "cat_bills", "location_city", "amber", 7, false, true),
        CategoryEntity("sub_fastag", "FASTag & Toll", "cat_bills", "toll", "amber", 8, false, true),
        CategoryEntity("sub_landline", "Landline & Postpaid", "cat_bills", "call", "amber", 9, false, true),
        // Insurance Subcategories
        CategoryEntity("sub_health_ins", "Health Insurance", "cat_insurance", "health_and_safety", "cyan", 1, false, true),
        CategoryEntity("sub_life_ins", "Life & Term Insurance", "cat_insurance", "verified_user", "cyan", 2, false, true),
        CategoryEntity("sub_vehicle_ins", "Car & Bike Insurance", "cat_insurance", "directions_car", "cyan", 3, false, true),
        CategoryEntity("sub_home_ins", "Home & General", "cat_insurance", "home", "cyan", 4, false, true),
        // Entertainment & Health
        CategoryEntity("sub_subscriptions", "Subscriptions", "cat_entertainment", "subscriptions", "pink", 1, false, true),
        CategoryEntity("sub_pharmacy", "Pharmacy", "cat_health", "medication", "rose", 1, false, true),
        CategoryEntity("sub_hospital", "Hospital & Clinic", "cat_health", "local_hospital", "rose", 2, false, true),
        CategoryEntity("sub_diagnostics", "Labs & Diagnostics", "cat_health", "science", "rose", 3, false, true),
        // Loans, EMIs & Financial Subcategories
        CategoryEntity("sub_bank_fees", "Bank Charges", "cat_financial", "account_balance", "slate", 1, false, true),
        CategoryEntity("sub_emi", "EMI & Installments", "cat_financial", "calendar_month", "slate", 2, false, true),
        CategoryEntity("sub_home_loan", "Home Loan", "cat_financial", "home", "slate", 3, false, true),
        CategoryEntity("sub_vehicle_loan", "Car & Bike Loan", "cat_financial", "directions_car", "slate", 4, false, true),
        CategoryEntity("sub_personal_loan", "Personal Loan", "cat_financial", "request_quote", "slate", 5, false, true),
        CategoryEntity("sub_taxes", "Income Tax & Govt Fees", "cat_financial", "gavel", "slate", 6, false, true),
        CategoryEntity("sub_gold_jewellery", "Gold & Jewellery", "cat_gold", "diamond", "amber", 1, false, true),
        CategoryEntity("sub_mf_sip", "Mutual Funds & SIP", "cat_gold", "savings", "amber", 2, false, true),
        CategoryEntity("sub_salary", "Salary", "cat_income", "payments", "emerald", 1, false, true)
    )

    fun defaultMerchantRules(): List<MerchantRuleEntity> = listOf(
        MerchantRuleEntity("rule_dmart", "DMART", "D-Mart", null, null, "cat_groceries", "sub_supermarket", MerchantType.SUPERMARKET.name, PurchaseChannel.OFFLINE.name, null, true),
        MerchantRuleEntity("rule_ratnadeep", "RATNADEEP", "Ratnadeep", null, null, "cat_groceries", "sub_supermarket", MerchantType.SUPERMARKET.name, PurchaseChannel.OFFLINE.name, null, true),
        MerchantRuleEntity("rule_vijetha", "VIJETHA", "Vijetha", null, null, "cat_groceries", "sub_supermarket", MerchantType.SUPERMARKET.name, PurchaseChannel.OFFLINE.name, null, true),
        MerchantRuleEntity("rule_swiggy", "SWIGGY", "Swiggy", null, null, "cat_food", "sub_food_delivery", MerchantType.FOOD_DELIVERY.name, PurchaseChannel.ONLINE.name, null, true),
        MerchantRuleEntity("rule_zomato", "ZOMATO", "Zomato", null, null, "cat_food", "sub_food_delivery", MerchantType.FOOD_DELIVERY.name, PurchaseChannel.ONLINE.name, null, true),
        MerchantRuleEntity("rule_amazon", "AMAZON", "Amazon", null, null, "cat_shopping", null, MerchantType.MARKETPLACE.name, PurchaseChannel.ONLINE.name, null, true),
        MerchantRuleEntity("rule_flipkart", "FLIPKART", "Flipkart", null, null, "cat_shopping", null, MerchantType.MARKETPLACE.name, PurchaseChannel.ONLINE.name, null, true),
        MerchantRuleEntity("rule_uber", "UBER", "Uber", null, null, "cat_transport", "sub_cab", MerchantType.TRANSPORT_PROVIDER.name, PurchaseChannel.ONLINE.name, null, true),
        MerchantRuleEntity("rule_bigbasket", "BIGBASKET", "BigBasket", null, null, "cat_groceries", "sub_supermarket", MerchantType.SUPERMARKET.name, PurchaseChannel.ONLINE.name, null, true),
        MerchantRuleEntity("rule_netflix", "NETFLIX", "Netflix", null, null, "cat_entertainment", "sub_subscriptions", MerchantType.SUBSCRIPTION.name, PurchaseChannel.ONLINE.name, PaymentMethod.AUTO_DEBIT.name, true),
        MerchantRuleEntity("rule_apollo", "APOLLO", "Apollo Pharmacy", null, null, "cat_health", "sub_pharmacy", MerchantType.PHARMACY.name, PurchaseChannel.OFFLINE.name, null, true),
        MerchantRuleEntity("rule_medplus", "MEDPLUS", "MedPlus", null, null, "cat_health", "sub_pharmacy", MerchantType.PHARMACY.name, PurchaseChannel.OFFLINE.name, null, true),
        MerchantRuleEntity("rule_airtel", "AIRTEL", "Airtel", null, null, "cat_bills", "sub_internet", MerchantType.UTILITY_PROVIDER.name, PurchaseChannel.ONLINE.name, null, true)
    )

    fun defaultSyncStates(): List<SyncStateEntity> = listOf(
        SyncStateEntity(
            sourceType = SourceType.SMS.name,
            lastStatus = SyncStatus.PERMISSION_REQUIRED.name,
            isEnabled = false
        ),
        SyncStateEntity(
            sourceType = SourceType.GMAIL.name,
            lastStatus = SyncStatus.NOT_CONNECTED.name,
            isEnabled = false
        ),
        SyncStateEntity(
            sourceType = SourceType.STATEMENT.name,
            lastStatus = SyncStatus.IDLE.name,
            isEnabled = true
        )
    )

    fun defaultBudgets(): List<BudgetEntity> = listOf(
        BudgetEntity("cat_food", 12000_00L, true),
        BudgetEntity("cat_groceries", 10000_00L, true),
        BudgetEntity("cat_shopping", 15000_00L, true),
        BudgetEntity("cat_transport", 6000_00L, true)
    )

    data class SampleSeed(
        val transactions: List<TransactionEntity>,
        val sources: List<TransactionSourceEntity>,
        val splits: List<SplitAllocationEntity>,
        val overrides: List<FieldOverrideEntity>
    )

    /**
     * Generates clearly-marked sample data (`isSampleData = true`) spanning current month and
     * previous month so charts, comparisons, online/offline splits, recurring detection,
     * heatmap, and review inbox are immediately meaningful on first launch.
     */
    fun generateSampleSeed(nowMillis: Long = System.currentTimeMillis()): SampleSeed {
        fun daysAgo(days: Int, hour: Int = 13, minute: Int = 15): Long {
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, -days)
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return minOf(cal.timeInMillis, nowMillis - 60_000L)
        }

        val txns = listOf(
            // Current month transactions
            TransactionEntity(
                id = "sample_txn_01",
                amountMinorUnits = 92000_00L,
                transactionType = TransactionType.INCOME.name,
                categoryId = "cat_income",
                subcategoryId = "sub_salary",
                merchantDisplayName = "Acme Tech Pvt Ltd",
                merchantType = MerchantType.EMPLOYER.name,
                purchaseChannel = PurchaseChannel.NOT_APPLICABLE.name,
                paymentMethod = PaymentMethod.BANK_TRANSFER.name,
                accountType = AccountType.SAVINGS_ACCOUNT.name,
                accountLabel = "HDFC ••4821",
                transactionAt = daysAgo(24, 10, 5),
                detectedAt = daysAgo(24, 10, 12),
                description = "Monthly Salary Credit (Sample)",
                primarySource = SourceType.SMS.name,
                reviewStatus = ReviewStatus.CONFIRMED.name,
                parseConfidence = 0.99f,
                isSampleData = true
            ),
            TransactionEntity(
                id = "sample_txn_02",
                amountMinorUnits = 24000_00L,
                transactionType = TransactionType.EXPENSE.name,
                categoryId = "cat_housing",
                merchantDisplayName = "Prestige Residency",
                merchantType = MerchantType.INDIVIDUAL.name,
                purchaseChannel = PurchaseChannel.ONLINE.name,
                paymentMethod = PaymentMethod.NET_BANKING.name,
                accountLabel = "HDFC ••4821",
                transactionAt = daysAgo(22, 9, 30),
                detectedAt = daysAgo(22, 9, 35),
                description = "Monthly House Rent",
                primarySource = SourceType.SMS.name,
                reviewStatus = ReviewStatus.CONFIRMED.name,
                parseConfidence = 0.98f,
                isSampleData = true
            ),
            TransactionEntity(
                id = "sample_txn_03",
                amountMinorUnits = 3450_00L,
                transactionType = TransactionType.EXPENSE.name,
                categoryId = "cat_groceries",
                subcategoryId = "sub_supermarket",
                merchantDisplayName = "D-Mart",
                merchantType = MerchantType.SUPERMARKET.name,
                purchaseChannel = PurchaseChannel.OFFLINE.name,
                paymentMethod = PaymentMethod.UPI.name,
                accountLabel = "HDFC ••4821",
                transactionAt = daysAgo(18, 19, 20),
                detectedAt = daysAgo(18, 19, 22),
                description = "Weekly groceries & household items (Split)",
                primarySource = SourceType.SMS.name,
                reviewStatus = ReviewStatus.CONFIRMED.name,
                parseConfidence = 0.95f,
                isSampleData = true
            ),
            TransactionEntity(
                id = "sample_txn_04",
                amountMinorUnits = 1499_00L,
                transactionType = TransactionType.EXPENSE.name,
                categoryId = "cat_shopping",
                subcategoryId = "sub_electronics",
                merchantDisplayName = "Amazon",
                merchantType = MerchantType.MARKETPLACE.name,
                purchaseChannel = PurchaseChannel.ONLINE.name,
                paymentMethod = PaymentMethod.CREDIT_CARD.name,
                accountType = AccountType.CREDIT_CARD.name,
                accountLabel = "ICICI Card ••9012",
                transactionAt = daysAgo(15, 21, 10),
                detectedAt = daysAgo(15, 21, 11),
                description = "USB-C fast charger & braided cable",
                notes = "Warranty valid till Dec 2027",
                tagsCsv = "Work,Electronics",
                primarySource = SourceType.GMAIL.name,
                reviewStatus = ReviewStatus.CONFIRMED.name,
                parseConfidence = 0.96f,
                isSampleData = true
            ),
            TransactionEntity(
                id = "sample_txn_05",
                amountMinorUnits = 640_00L,
                transactionType = TransactionType.EXPENSE.name,
                categoryId = "cat_food",
                subcategoryId = "sub_food_delivery",
                merchantDisplayName = "Swiggy",
                merchantType = MerchantType.FOOD_DELIVERY.name,
                purchaseChannel = PurchaseChannel.ONLINE.name,
                paymentMethod = PaymentMethod.UPI.name,
                accountLabel = "HDFC ••4821",
                transactionAt = daysAgo(12, 20, 45),
                detectedAt = daysAgo(12, 20, 47),
                description = "Dinner order",
                primarySource = SourceType.SMS.name,
                reviewStatus = ReviewStatus.CONFIRMED.name,
                parseConfidence = 0.97f,
                isSampleData = true
            ),
            TransactionEntity(
                id = "sample_txn_06",
                amountMinorUnits = 2650_00L,
                transactionType = TransactionType.EXPENSE.name,
                categoryId = "cat_transport",
                subcategoryId = "sub_fuel",
                merchantDisplayName = "HPCL Petrol Pump",
                merchantType = MerchantType.FUEL_STATION.name,
                purchaseChannel = PurchaseChannel.OFFLINE.name,
                paymentMethod = PaymentMethod.CREDIT_CARD.name,
                accountLabel = "ICICI ••9012",
                transactionAt = daysAgo(10, 8, 40),
                detectedAt = daysAgo(10, 8, 42),
                description = "Full tank petrol",
                primarySource = SourceType.SMS.name,
                reviewStatus = ReviewStatus.CONFIRMED.name,
                parseConfidence = 0.94f,
                isSampleData = true
            ),
            TransactionEntity(
                id = "sample_txn_07",
                amountMinorUnits = 649_00L,
                transactionType = TransactionType.EXPENSE.name,
                categoryId = "cat_entertainment",
                subcategoryId = "sub_subscriptions",
                merchantDisplayName = "Netflix",
                merchantType = MerchantType.SUBSCRIPTION.name,
                purchaseChannel = PurchaseChannel.ONLINE.name,
                paymentMethod = PaymentMethod.AUTO_DEBIT.name,
                accountType = AccountType.CREDIT_CARD.name,
                accountLabel = "ICICI Card ••9012",
                transactionAt = daysAgo(9, 6, 15),
                detectedAt = daysAgo(9, 6, 20),
                description = "Monthly streaming subscription",
                primarySource = SourceType.GMAIL.name,
                reviewStatus = ReviewStatus.CONFIRMED.name,
                parseConfidence = 0.98f,
                isSampleData = true
            ),
            TransactionEntity(
                id = "sample_txn_08",
                amountMinorUnits = 1180_00L,
                transactionType = TransactionType.EXPENSE.name,
                categoryId = "cat_bills",
                subcategoryId = "sub_electricity",
                merchantDisplayName = "BESCOM Power",
                merchantType = MerchantType.UTILITY_PROVIDER.name,
                purchaseChannel = PurchaseChannel.ONLINE.name,
                paymentMethod = PaymentMethod.UPI.name,
                accountLabel = "HDFC ••4821",
                transactionAt = daysAgo(7, 11, 0),
                detectedAt = daysAgo(7, 11, 3),
                description = "Monthly electricity bill",
                primarySource = SourceType.SMS.name,
                reviewStatus = ReviewStatus.CONFIRMED.name,
                parseConfidence = 0.96f,
                isSampleData = true
            ),
            TransactionEntity(
                id = "sample_txn_09",
                amountMinorUnits = 5000_00L,
                transactionType = TransactionType.SELF_TRANSFER.name,
                categoryId = null,
                merchantDisplayName = "Self Transfer • HDFC → ICICI",
                merchantType = MerchantType.BANK.name,
                purchaseChannel = PurchaseChannel.NOT_APPLICABLE.name,
                paymentMethod = PaymentMethod.BANK_TRANSFER.name,
                accountType = AccountType.SAVINGS_ACCOUNT.name,
                accountLabel = "HDFC ••4821",
                counterpartyAccount = "ICICI ••3344",
                transactionAt = daysAgo(6, 14, 15),
                detectedAt = daysAgo(6, 14, 18),
                description = "Own account transfer (excluded from spending & income)",
                primarySource = SourceType.SMS.name,
                reviewStatus = ReviewStatus.CONFIRMED.name,
                parseConfidence = 0.96f,
                isSampleData = true
            ),
            TransactionEntity(
                id = "sample_txn_17",
                amountMinorUnits = 8500_00L,
                transactionType = TransactionType.CARD_BILL_PAYMENT.name,
                categoryId = null,
                merchantDisplayName = "Card Bill Payment • ICICI Card ••9012",
                merchantType = MerchantType.BANK.name,
                purchaseChannel = PurchaseChannel.NOT_APPLICABLE.name,
                paymentMethod = PaymentMethod.UPI.name,
                accountType = AccountType.SAVINGS_ACCOUNT.name,
                accountLabel = "HDFC ••4821",
                counterpartyAccount = "ICICI Card ••9012",
                transactionAt = daysAgo(5, 11, 20),
                detectedAt = daysAgo(5, 11, 22),
                description = "Credit card bill payment (not double-counted as expense)",
                primarySource = SourceType.SMS.name,
                reviewStatus = ReviewStatus.CONFIRMED.name,
                parseConfidence = 0.97f,
                isSampleData = true
            ),
            TransactionEntity(
                id = "sample_txn_10",
                amountMinorUnits = 420_00L,
                transactionType = TransactionType.REFUND.name,
                categoryId = "cat_shopping",
                merchantDisplayName = "Amazon",
                merchantType = MerchantType.MARKETPLACE.name,
                purchaseChannel = PurchaseChannel.ONLINE.name,
                paymentMethod = PaymentMethod.CREDIT_CARD.name,
                accountLabel = "ICICI ••9012",
                transactionAt = daysAgo(5, 16, 40),
                detectedAt = daysAgo(5, 16, 42),
                description = "Refund for cancelled item",
                primarySource = SourceType.GMAIL.name,
                reviewStatus = ReviewStatus.CONFIRMED.name,
                parseConfidence = 0.95f,
                isSampleData = true
            ),
            TransactionEntity(
                id = "sample_txn_11",
                amountMinorUnits = 2000_00L,
                transactionType = TransactionType.CASH_WITHDRAWAL.name,
                categoryId = null,
                merchantDisplayName = "HDFC ATM Koramangala",
                merchantType = MerchantType.BANK.name,
                purchaseChannel = PurchaseChannel.CASH.name,
                paymentMethod = PaymentMethod.DEBIT_CARD.name,
                accountType = AccountType.SAVINGS_ACCOUNT.name,
                accountLabel = "HDFC ••4821",
                transactionAt = daysAgo(4, 17, 25),
                detectedAt = daysAgo(4, 17, 26),
                description = "ATM cash withdrawal (tracked separately)",
                primarySource = SourceType.SMS.name,
                reviewStatus = ReviewStatus.CONFIRMED.name,
                parseConfidence = 0.97f,
                isSampleData = true
            ),
            TransactionEntity(
                id = "sample_txn_12",
                amountMinorUnits = 945_00L,
                transactionType = TransactionType.EXPENSE.name,
                categoryId = "cat_food",
                subcategoryId = "sub_restaurants",
                merchantDisplayName = "MTR Restaurant",
                merchantType = MerchantType.RESTAURANT.name,
                purchaseChannel = PurchaseChannel.OFFLINE.name,
                paymentMethod = PaymentMethod.UPI.name,
                accountLabel = "HDFC ••4821",
                transactionAt = daysAgo(3, 13, 10),
                detectedAt = daysAgo(3, 13, 12),
                description = "Family weekend lunch",
                tagsCsv = "Family",
                primarySource = SourceType.MANUAL.name,
                reviewStatus = ReviewStatus.CONFIRMED.name,
                parseConfidence = 1.0f,
                isSampleData = true
            ),
            TransactionEntity(
                id = "sample_txn_13",
                amountMinorUnits = 899_00L,
                transactionType = TransactionType.EXPENSE.name,
                categoryId = "cat_bills",
                subcategoryId = "sub_internet",
                merchantDisplayName = "Airtel",
                merchantType = MerchantType.UTILITY_PROVIDER.name,
                purchaseChannel = PurchaseChannel.ONLINE.name,
                paymentMethod = PaymentMethod.UPI.name,
                accountLabel = "HDFC ••4821",
                transactionAt = daysAgo(2, 11, 20),
                detectedAt = daysAgo(2, 11, 25),
                description = "Broadband monthly plan",
                primarySource = SourceType.SMS.name,
                reviewStatus = ReviewStatus.CONFIRMED.name,
                parseConfidence = 0.96f,
                isSampleData = true
            ),
            TransactionEntity(
                id = "sample_txn_14",
                amountMinorUnits = 380_00L,
                transactionType = TransactionType.EXPENSE.name,
                categoryId = "cat_health",
                subcategoryId = "sub_pharmacy",
                merchantDisplayName = "Apollo Pharmacy",
                merchantType = MerchantType.PHARMACY.name,
                purchaseChannel = PurchaseChannel.OFFLINE.name,
                paymentMethod = PaymentMethod.CASH.name,
                accountType = AccountType.CASH.name,
                accountLabel = "Cash Wallet",
                transactionAt = daysAgo(1, 18, 5),
                detectedAt = daysAgo(1, 18, 5),
                description = "Vitamins & first aid",
                primarySource = SourceType.MANUAL.name,
                reviewStatus = ReviewStatus.CONFIRMED.name,
                parseConfidence = 1.0f,
                isSampleData = true
            ),
            TransactionEntity(
                id = "sample_txn_15",
                amountMinorUnits = 1299_00L,
                transactionType = TransactionType.EXPENSE.name,
                categoryId = "cat_misc",
                merchantDisplayName = "RAZORPAY*PAYU 8821",
                merchantType = MerchantType.UNKNOWN.name,
                purchaseChannel = PurchaseChannel.ONLINE.name,
                paymentMethod = PaymentMethod.UPI.name,
                accountLabel = "HDFC ••4821",
                transactionAt = daysAgo(0, 11, 15),
                detectedAt = daysAgo(0, 11, 18),
                description = "UPI debit via Razorpay gateway",
                primarySource = SourceType.SMS.name,
                reviewStatus = ReviewStatus.NEEDS_REVIEW.name,
                reviewReason = "Unrecognised gateway merchant — please assign category",
                parseConfidence = 0.54f,
                isSampleData = true
            ),
            TransactionEntity(
                id = "sample_txn_16",
                amountMinorUnits = 640_00L,
                transactionType = TransactionType.EXPENSE.name,
                categoryId = "cat_food",
                subcategoryId = "sub_food_delivery",
                merchantDisplayName = "Swiggy Order #9124",
                merchantType = MerchantType.FOOD_DELIVERY.name,
                purchaseChannel = PurchaseChannel.ONLINE.name,
                paymentMethod = PaymentMethod.UPI.name,
                accountLabel = "HDFC ••4821",
                transactionAt = daysAgo(12, 20, 49),
                detectedAt = daysAgo(12, 21, 0),
                description = "Email receipt matches existing SMS debit",
                primarySource = SourceType.GMAIL.name,
                reviewStatus = ReviewStatus.DUPLICATE_CANDIDATE.name,
                reviewReason = "Likely duplicate of Swiggy (₹640.00, 4 min apart)",
                duplicateCandidateOfId = "sample_txn_05",
                parseConfidence = 0.88f,
                isSampleData = true
            ),
            // Previous month records for comparison & recurring detection
            TransactionEntity(
                id = "sample_prev_01",
                amountMinorUnits = 92000_00L,
                transactionType = TransactionType.INCOME.name,
                categoryId = "cat_income",
                subcategoryId = "sub_salary",
                merchantDisplayName = "Acme Tech Pvt Ltd",
                merchantType = MerchantType.EMPLOYER.name,
                purchaseChannel = PurchaseChannel.NOT_APPLICABLE.name,
                paymentMethod = PaymentMethod.BANK_TRANSFER.name,
                accountLabel = "HDFC ••4821",
                transactionAt = daysAgo(54, 10, 0),
                detectedAt = daysAgo(54, 10, 5),
                description = "Monthly Salary Credit (Sample)",
                primarySource = SourceType.SMS.name,
                reviewStatus = ReviewStatus.CONFIRMED.name,
                parseConfidence = 0.99f,
                isSampleData = true
            ),
            TransactionEntity(
                id = "sample_prev_02",
                amountMinorUnits = 24000_00L,
                transactionType = TransactionType.EXPENSE.name,
                categoryId = "cat_housing",
                merchantDisplayName = "Prestige Residency",
                merchantType = MerchantType.INDIVIDUAL.name,
                purchaseChannel = PurchaseChannel.ONLINE.name,
                paymentMethod = PaymentMethod.NET_BANKING.name,
                accountLabel = "HDFC ••4821",
                transactionAt = daysAgo(52, 9, 30),
                detectedAt = daysAgo(52, 9, 35),
                description = "Monthly House Rent",
                primarySource = SourceType.SMS.name,
                reviewStatus = ReviewStatus.CONFIRMED.name,
                parseConfidence = 0.98f,
                isSampleData = true
            ),
            TransactionEntity(
                id = "sample_prev_03",
                amountMinorUnits = 649_00L,
                transactionType = TransactionType.EXPENSE.name,
                categoryId = "cat_entertainment",
                subcategoryId = "sub_subscriptions",
                merchantDisplayName = "Netflix",
                merchantType = MerchantType.SUBSCRIPTION.name,
                purchaseChannel = PurchaseChannel.ONLINE.name,
                paymentMethod = PaymentMethod.AUTO_DEBIT.name,
                accountLabel = "ICICI ••9012",
                transactionAt = daysAgo(39, 6, 15),
                detectedAt = daysAgo(39, 6, 18),
                description = "Monthly streaming subscription",
                primarySource = SourceType.GMAIL.name,
                reviewStatus = ReviewStatus.CONFIRMED.name,
                parseConfidence = 0.98f,
                isSampleData = true
            ),
            TransactionEntity(
                id = "sample_prev_04",
                amountMinorUnits = 899_00L,
                transactionType = TransactionType.EXPENSE.name,
                categoryId = "cat_bills",
                subcategoryId = "sub_internet",
                merchantDisplayName = "Airtel",
                merchantType = MerchantType.UTILITY_PROVIDER.name,
                purchaseChannel = PurchaseChannel.ONLINE.name,
                paymentMethod = PaymentMethod.UPI.name,
                accountLabel = "HDFC ••4821",
                transactionAt = daysAgo(33, 11, 20),
                detectedAt = daysAgo(33, 11, 22),
                description = "Broadband monthly plan",
                primarySource = SourceType.SMS.name,
                reviewStatus = ReviewStatus.CONFIRMED.name,
                parseConfidence = 0.96f,
                isSampleData = true
            ),
            TransactionEntity(
                id = "sample_prev_05",
                amountMinorUnits = 2890_00L,
                transactionType = TransactionType.EXPENSE.name,
                categoryId = "cat_groceries",
                subcategoryId = "sub_supermarket",
                merchantDisplayName = "D-Mart",
                merchantType = MerchantType.SUPERMARKET.name,
                purchaseChannel = PurchaseChannel.OFFLINE.name,
                paymentMethod = PaymentMethod.UPI.name,
                accountLabel = "HDFC ••4821",
                transactionAt = daysAgo(40, 18, 0),
                detectedAt = daysAgo(40, 18, 4),
                description = "Supermarket groceries",
                primarySource = SourceType.SMS.name,
                reviewStatus = ReviewStatus.CONFIRMED.name,
                parseConfidence = 0.95f,
                isSampleData = true
            ),
            TransactionEntity(
                id = "sample_prev_06",
                amountMinorUnits = 1120_00L,
                transactionType = TransactionType.EXPENSE.name,
                categoryId = "cat_food",
                subcategoryId = "sub_restaurants",
                merchantDisplayName = "MTR Restaurant",
                merchantType = MerchantType.RESTAURANT.name,
                purchaseChannel = PurchaseChannel.OFFLINE.name,
                paymentMethod = PaymentMethod.UPI.name,
                accountLabel = "HDFC ••4821",
                transactionAt = daysAgo(36, 13, 30),
                detectedAt = daysAgo(36, 13, 32),
                description = "Family dinner",
                primarySource = SourceType.SMS.name,
                reviewStatus = ReviewStatus.CONFIRMED.name,
                parseConfidence = 0.93f,
                isSampleData = true
            ),
            TransactionEntity(
                id = "sample_prev_07",
                amountMinorUnits = 3250_00L,
                transactionType = TransactionType.EXPENSE.name,
                categoryId = "cat_shopping",
                subcategoryId = "sub_clothing",
                merchantDisplayName = "Flipkart",
                merchantType = MerchantType.MARKETPLACE.name,
                purchaseChannel = PurchaseChannel.ONLINE.name,
                paymentMethod = PaymentMethod.CREDIT_CARD.name,
                accountLabel = "ICICI ••9012",
                transactionAt = daysAgo(45, 22, 0),
                detectedAt = daysAgo(45, 22, 3),
                description = "Winter jacket order",
                primarySource = SourceType.GMAIL.name,
                reviewStatus = ReviewStatus.CONFIRMED.name,
                parseConfidence = 0.95f,
                isSampleData = true
            )
        )

        val sources = txns.filter { it.primarySource != SourceType.MANUAL.name }.map { txn ->
            TransactionSourceEntity(
                id = "src_${txn.id}",
                transactionId = txn.id,
                sourceType = txn.primarySource,
                sourceItemId = "sample_${txn.id}",
                sourceTimestamp = txn.transactionAt,
                sourceSenderOrLabel = if (txn.primarySource == SourceType.SMS.name) "VK-HDFCBK" else "receipts@store.example",
                sourceDescriptionSnippet = txn.description,
                sourceReferenceNumber = "REF${txn.id.takeLast(4).uppercase()}",
                parseConfidence = txn.parseConfidence
            )
        }

        // Split example: D-Mart ₹3,450 split into Groceries ₹2,650 + Household ₹800
        val splits = listOf(
            SplitAllocationEntity("split_sample_1", "sample_txn_03", "cat_groceries", "sub_supermarket", 2650_00L, "Staples & fresh produce"),
            SplitAllocationEntity("split_sample_2", "sample_txn_03", "cat_shopping", "sub_household", 800_00L, "Cleaning & kitchenware")
        )

        val overrides = listOf(
            FieldOverrideEntity(
                transactionId = "sample_txn_04",
                fieldName = "merchantDisplayName",
                detectedValue = "AMAZON PAY INDIA PVT LTD",
                currentValue = "Amazon",
                isUserOverridden = true,
                changeOrigin = ChangeOrigin.USER.name
            )
        )

        return SampleSeed(txns, sources, splits, overrides)
    }
}
