package com.zxn.wallet.ui.common

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.DirectionsTransit
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.ui.graphics.vector.ImageVector
import com.zxn.wallet.domain.model.AccountType

/** Icons are stored in the DB as string keys so they survive refactors. */
fun iconFor(key: String): ImageVector = when (key) {
    "restaurant" -> Icons.Rounded.Restaurant
    "groceries" -> Icons.Rounded.ShoppingCart
    "transport" -> Icons.Rounded.DirectionsBus
    "shopping" -> Icons.Rounded.ShoppingBag
    "bills" -> Icons.Rounded.ReceiptLong
    "home" -> Icons.Rounded.Home
    "health" -> Icons.Rounded.HealthAndSafety
    "entertainment" -> Icons.Rounded.Movie
    "education" -> Icons.Rounded.School
    "travel" -> Icons.Rounded.Flight
    "subscriptions" -> Icons.Rounded.Subscriptions
    "salary" -> Icons.Rounded.Payments
    "work" -> Icons.Rounded.Work
    "gift" -> Icons.Rounded.CardGiftcard
    "invest" -> Icons.Rounded.TrendingUp
    "refund" -> Icons.Rounded.Replay
    "cash" -> Icons.Rounded.Payments
    "card" -> Icons.Rounded.CreditCard
    "bank" -> Icons.Rounded.AccountBalance
    "transit" -> Icons.Rounded.DirectionsTransit
    "savings" -> Icons.Rounded.Savings
    "wallet" -> Icons.Rounded.AccountBalanceWallet
    "transfer" -> Icons.Rounded.SwapHoriz
    "more" -> Icons.Rounded.MoreHoriz
    "repeat" -> Icons.Rounded.Repeat
    "sparkle" -> Icons.Rounded.AutoAwesome
    "theme" -> Icons.Rounded.DarkMode
    "currency" -> Icons.Rounded.AttachMoney
    "lock" -> Icons.Rounded.Lock
    "upload" -> Icons.Rounded.FileUpload
    "download" -> Icons.Rounded.FileDownload
    "backup" -> Icons.Rounded.Backup
    "restore" -> Icons.Rounded.Restore
    "budget" -> Icons.Rounded.Flag
    "car" -> Icons.Rounded.DirectionsCar
    "fitness" -> Icons.Rounded.FitnessCenter
    "coffee" -> Icons.Rounded.LocalCafe
    "fuel" -> Icons.Rounded.LocalGasStation
    "music" -> Icons.Rounded.MusicNote
    "pets" -> Icons.Rounded.Pets
    "phone" -> Icons.Rounded.PhoneAndroid
    "kids" -> Icons.Rounded.ChildCare
    "games" -> Icons.Rounded.SportsEsports
    else -> Icons.Rounded.Category
}

/** Icons the user can pick for a custom category. */
val CategoryIconKeys = listOf(
    "restaurant", "coffee", "groceries", "shopping", "transport", "car", "fuel", "bills", "home", "health",
    "fitness", "entertainment", "games", "music", "education", "travel", "subscriptions", "phone", "pets", "kids",
    "salary", "work", "gift", "invest", "refund", "savings", "more",
)

fun AccountType.iconKey(): String = when (this) {
    AccountType.CASH -> "cash"
    AccountType.CARD -> "card"
    AccountType.BANK -> "bank"
    AccountType.TRANSIT -> "transit"
    AccountType.SAVINGS -> "savings"
    AccountType.OTHER -> "wallet"
}
