package com.example.model

data class CategoryDefinition(
    val group: String,
    val nameEn: String,
    val nameUr: String,
    val defaultEssential: Boolean
)

object PakistanCategories {

    val incomeCategories: List<CategoryDefinition> = listOf(
        CategoryDefinition("INCOME", "Monthly Salary", "ماہانہ تنخواہ", true),
        CategoryDefinition("INCOME", "Business Income", "کاروباری آمدنی", true),
        CategoryDefinition("INCOME", "Freelance Income", "فری لانس آمدنی", true),
        CategoryDefinition("INCOME", "Rental Income", "کرایہ آمدنی", true),
        CategoryDefinition("INCOME", "Commission", "کمیشن", true),
        CategoryDefinition("INCOME", "Part-Time Income", "پارٹ ٹائم آمدنی", true),
        CategoryDefinition("INCOME", "Investment Income", "سرمایہ کاری منافع", true),
        CategoryDefinition("INCOME", "Family Contribution", "خاندانی حصہ", true),
        CategoryDefinition("INCOME", "Other Income", "دیگر آمدنی", true)
    )

    val expenseCategories: List<CategoryDefinition> = listOf(
        // HOUSEHOLD
        CategoryDefinition("HOUSEHOLD", "Groceries", "راشن اور کریانہ", true),
        CategoryDefinition("HOUSEHOLD", "Vegetables & Fruits", "سبزیاں اور پھل", true),
        CategoryDefinition("HOUSEHOLD", "Meat & Poultry", "گوشت اور مرغی", true),
        CategoryDefinition("HOUSEHOLD", "Milk & Dairy", "دودھ اور ڈیری", true),
        CategoryDefinition("HOUSEHOLD", "Drinking Water", "پینے کا پانی", true),
        CategoryDefinition("HOUSEHOLD", "Household Supplies", "گھریلو سامان", true),
        CategoryDefinition("HOUSEHOLD", "Cleaning Products", "صفائی کا سامان", true),
        CategoryDefinition("HOUSEHOLD", "Home Maintenance", "گھر کی مرمت", true),

        // UTILITIES
        CategoryDefinition("UTILITIES", "Electricity", "بجلی کا بل", true),
        CategoryDefinition("UTILITIES", "Gas", "گیس کا بل", true),
        CategoryDefinition("UTILITIES", "Water", "پانی کا بل", true),
        CategoryDefinition("UTILITIES", "Internet", "انٹرنیٹ", true),
        CategoryDefinition("UTILITIES", "Mobile Phone", "موبائل لوڈ / پیکج", true),
        CategoryDefinition("UTILITIES", "Cable TV", "کیبل ٹی وی", false),
        CategoryDefinition("UTILITIES", "Generator Fuel", "جنریٹر / یو پی ایس", true),

        // TRANSPORT
        CategoryDefinition("TRANSPORT", "Petrol", "پیٹرول", true),
        CategoryDefinition("TRANSPORT", "Diesel", "ڈیزل", true),
        CategoryDefinition("TRANSPORT", "Public Transport", "پبلک ٹرانسپورٹ", true),
        CategoryDefinition("TRANSPORT", "Ride-Hailing", "ان ڈرائیو / کریم / یانگو", false),
        CategoryDefinition("TRANSPORT", "Vehicle Maintenance", "گاڑی کی مرمت", true),
        CategoryDefinition("TRANSPORT", "Parking", "پارکنگ", false),
        CategoryDefinition("TRANSPORT", "Tolls", "ٹول ٹیکس", true),

        // FAMILY
        CategoryDefinition("FAMILY", "School Fees", "اسکول فیس", true),
        CategoryDefinition("FAMILY", "Tuition", "ٹیوشن", true),
        CategoryDefinition("FAMILY", "Books & Stationery", "کتابیں اور اسٹیشنری", true),
        CategoryDefinition("FAMILY", "Medical Expenses", "علاج معالجہ", true),
        CategoryDefinition("FAMILY", "Medicines", "ادویات", true),
        CategoryDefinition("FAMILY", "Clothing", "کپڑے اور جوتے", false),
        CategoryDefinition("FAMILY", "Family Support", "خاندان کی مدد", true),
        CategoryDefinition("FAMILY", "Children's Activities", "بچوں کی سرگرمیاں", false),

        // LIFESTYLE
        CategoryDefinition("LIFESTYLE", "Restaurants", "ریسٹورنٹ اور فوڈ", false),
        CategoryDefinition("LIFESTYLE", "Shopping", "شاپنگ", false),
        CategoryDefinition("LIFESTYLE", "Entertainment", "تفریح", false),
        CategoryDefinition("LIFESTYLE", "Personal Care", "ذاتی دیکھ بھال", false),
        CategoryDefinition("LIFESTYLE", "Travel", "سفر", false),
        CategoryDefinition("LIFESTYLE", "Gifts", "تحائف", false),
        CategoryDefinition("LIFESTYLE", "Subscriptions", "سبسکرپشنز", false),

        // FINANCIAL
        CategoryDefinition("FINANCIAL", "Loan Repayments", "قرض کی واپسی", true),
        CategoryDefinition("FINANCIAL", "Credit Card Payments", "کریڈٹ کارڈ ادائیگی", true),
        CategoryDefinition("FINANCIAL", "Savings", "بچت", true),
        CategoryDefinition("FINANCIAL", "Committee Contributions", "کمیٹی", true),
        CategoryDefinition("FINANCIAL", "Charity & Donations", "زکوٰۃ اور صدقہ", false),
        CategoryDefinition("FINANCIAL", "Insurance", "انشورنس / تکافل", true),

        // OTHER
        CategoryDefinition("OTHER", "House Rent", "گھر کا کرایہ", true),
        CategoryDefinition("OTHER", "Miscellaneous", "متفرق اخراجات", false)
    )

    val billCategories: List<String> = listOf(
        "Electricity",
        "Gas",
        "Water",
        "Internet",
        "Mobile Phone",
        "House Rent",
        "School Fees",
        "Tuition",
        "Loan Repayments",
        "Credit Card Payments",
        "Insurance",
        "Subscriptions",
        "Other"
    )

    val goalPresets: List<String> = listOf(
        "Emergency Fund",
        "New Mobile Phone",
        "Home Appliances",
        "Children's Education",
        "Family Holiday",
        "Vehicle Purchase",
        "House Deposit",
        "Wedding Expenses",
        "Personal Savings"
    )

    fun findExpenseCategory(name: String): CategoryDefinition {
        val normalized = name.trim()
        return expenseCategories.firstOrNull {
            it.nameEn.equals(normalized, ignoreCase = true)
        } ?: CategoryDefinition("OTHER", normalized.ifBlank { "Miscellaneous" }, "متفرق", false)
    }

    fun displayCategory(name: String, language: AppLanguage): String {
        if (language == AppLanguage.EN) return name
        val match = (expenseCategories + incomeCategories).firstOrNull {
            it.nameEn.equals(name, ignoreCase = true)
        }
        return match?.nameUr ?: name
    }

    fun groupLabel(group: String, language: AppLanguage): String {
        return if (language == AppLanguage.EN) {
            group.lowercase().replaceFirstChar { it.uppercase() }
        } else {
            when (group.uppercase()) {
                "HOUSEHOLD" -> "گھریلو"
                "UTILITIES" -> "بلز اور یوٹیلیٹیز"
                "TRANSPORT" -> "سفر اور ٹرانسپورٹ"
                "FAMILY" -> "خاندان اور تعلیم"
                "LIFESTYLE" -> "لائف اسٹائل"
                "FINANCIAL" -> "مالیات اور کمیٹی"
                "INCOME" -> "آمدنی"
                else -> "دیگر"
            }
        }
    }
}
