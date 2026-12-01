package com.zxn.wallet.ai.suggest

/**
 * Starter vocabulary for the built-in categories (keyed by CategoryEntity.defaultKey) so suggestions
 * work from day one. The user's own history quickly outweighs these (see CategorySuggester).
 * Also used by the assistant to recognise category names ("coffee" -> Food & Drink).
 */
object SeedKeywords {
    val byKey: Map<String, List<String>> = mapOf(
        "food" to listOf("restaurant", "cafe", "coffee", "starbucks", "mcdonalds", "burger", "pizza", "lunch", "dinner", "breakfast", "takeout", "kfc", "bakery", "sushi", "ramen", "tea", "pub", "drinks", "dining", "eating"),
        "groceries" to listOf("grocery", "groceries", "supermarket", "walmart", "costco", "aldi", "lidl", "tesco", "carrefour", "market", "vegetables", "fruit", "milk", "bread", "whole foods"),
        "transport" to listOf("uber", "lyft", "taxi", "bus", "train", "metro", "fuel", "gas", "petrol", "parking", "toll", "bolt", "tram", "transit"),
        "shopping" to listOf("amazon", "clothes", "shoes", "mall", "ikea", "zara", "ebay", "electronics", "gadget", "shopping"),
        "bills" to listOf("electricity", "water", "internet", "utility", "utilities", "wifi", "insurance", "phone bill", "mobile plan", "bill"),
        "rent" to listOf("rent", "landlord", "mortgage", "lease"),
        "health" to listOf("pharmacy", "doctor", "dentist", "hospital", "medicine", "clinic", "gym", "therapy", "vitamins"),
        "entertainment" to listOf("cinema", "movie", "concert", "games", "steam", "playstation", "theatre", "bowling", "festival"),
        "education" to listOf("tuition", "course", "books", "school", "udemy", "coursera", "university", "exam"),
        "travel" to listOf("hotel", "airbnb", "flight", "booking", "hostel", "airline", "visa", "vacation", "trip"),
        "subscriptions" to listOf("netflix", "spotify", "youtube", "disney", "hulu", "icloud", "subscription", "membership", "prime"),
        "salary" to listOf("salary", "payroll", "paycheck", "wage", "employer"),
        "freelance" to listOf("freelance", "invoice", "client", "contract", "gig"),
        "gifts" to listOf("gift", "birthday", "present"),
        "investments" to listOf("dividend", "interest", "stocks", "crypto", "etf"),
        "refunds" to listOf("refund", "reimbursement", "cashback", "return"),
    )
}
