package com.himangdg.walletme.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector

/** Ikon yang bisa dipilih untuk kategori, rekening & target. Kunci disimpan di database. */
object AppIcons {
    val all: List<Pair<String, ImageVector>> = listOf(
        "wallet" to Icons.Filled.AccountBalanceWallet,
        "bank" to Icons.Filled.AccountBalance,
        "phone" to Icons.Filled.PhoneAndroid,
        "card" to Icons.Filled.CreditCard,
        "paylater" to Icons.Filled.Schedule,
        "savings" to Icons.Filled.Savings,
        "invest" to Icons.Filled.ShowChart,
        "cash" to Icons.Filled.Payments,
        "money" to Icons.Filled.AttachMoney,
        "work" to Icons.Filled.Work,
        "star" to Icons.Filled.Star,
        "store" to Icons.Filled.Storefront,
        "marketplace" to Icons.Filled.ShoppingCart,
        "bag" to Icons.Filled.ShoppingBag,
        "mall" to Icons.Filled.LocalMall,
        "grocery" to Icons.Filled.LocalGroceryStore,
        "food" to Icons.Filled.Restaurant,
        "cafe" to Icons.Filled.LocalCafe,
        "fastfood" to Icons.Filled.Fastfood,
        "cake" to Icons.Filled.Cake,
        "car" to Icons.Filled.DirectionsCar,
        "motor" to Icons.Filled.TwoWheeler,
        "fuel" to Icons.Filled.LocalGasStation,
        "bus" to Icons.Filled.DirectionsBus,
        "train" to Icons.Filled.Train,
        "taxi" to Icons.Filled.LocalTaxi,
        "flight" to Icons.Filled.Flight,
        "shipping" to Icons.Filled.LocalShipping,
        "bolt" to Icons.Filled.Bolt,
        "water" to Icons.Filled.Opacity,
        "wifi" to Icons.Filled.Wifi,
        "tv" to Icons.Filled.Tv,
        "home" to Icons.Filled.Home,
        "build" to Icons.Filled.Build,
        "receipt" to Icons.Filled.Receipt,
        "loan" to Icons.Filled.RequestQuote,
        "health" to Icons.Filled.LocalHospital,
        "medicine" to Icons.Filled.LocalPharmacy,
        "fitness" to Icons.Filled.FitnessCenter,
        "spa" to Icons.Filled.Spa,
        "school" to Icons.Filled.School,
        "book" to Icons.Filled.Book,
        "child" to Icons.Filled.ChildCare,
        "pets" to Icons.Filled.Pets,
        "movie" to Icons.Filled.Movie,
        "game" to Icons.Filled.SportsEsports,
        "music" to Icons.Filled.MusicNote,
        "travel" to Icons.Filled.BeachAccess,
        "hotel" to Icons.Filled.Hotel,
        "gift" to Icons.Filled.CardGiftcard,
        "charity" to Icons.Filled.VolunteerActivism,
        "love" to Icons.Filled.Favorite,
        "clothes" to Icons.Filled.Checkroom,
        "beauty" to Icons.Filled.Face,
        "haircut" to Icons.Filled.ContentCut,
        "laptop" to Icons.Filled.Laptop,
        "phone_bill" to Icons.Filled.Smartphone,
        "celebration" to Icons.Filled.Celebration,
        "trophy" to Icons.Filled.EmojiEvents,
        "diamond" to Icons.Filled.Stars,
        "security" to Icons.Filled.Security,
        "income" to Icons.Filled.ArrowDownward,
        "category" to Icons.Filled.Category,
        "more" to Icons.Filled.MoreHoriz
    )

    private val map = all.toMap()

    fun get(key: String?): ImageVector = map[key] ?: Icons.Filled.Category

    val colors: List<Long> = listOf(
        0xFF34D399, 0xFF4ADE80, 0xFFA3E635, 0xFFFACC15, 0xFFFBBF24, 0xFFF59E0B, 0xFFFB923C, 0xFFF87171,
        0xFFEF4444, 0xFFFB7185, 0xFFF472B6, 0xFFC084FC, 0xFFA78BFA, 0xFF818CF8, 0xFF60A5FA, 0xFF38BDF8,
        0xFF22D3EE, 0xFF2DD4BF, 0xFF94A3B8, 0xFF64748B
    )
}
