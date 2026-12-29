package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.BakeryDining
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Chair
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.DeliveryDining
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.LocalTaxi
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.RequestQuote
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.SetMeal
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Store
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.Toll
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.PeriodFilter
import com.example.ui.theme.CatAmber
import com.example.ui.theme.CatCobalt
import com.example.ui.theme.CatCoral
import com.example.ui.theme.CatCyan
import com.example.ui.theme.CatEmerald
import com.example.ui.theme.CatIndigo
import com.example.ui.theme.CatLime
import com.example.ui.theme.CatOrange
import com.example.ui.theme.CatPink
import com.example.ui.theme.CatRose
import com.example.ui.theme.CatSlate
import com.example.ui.theme.CatTeal
import com.example.ui.theme.CatViolet

fun iconForKey(key: String?): ImageVector = when (key) {
    "restaurant" -> Icons.Rounded.Restaurant
    "delivery_dining" -> Icons.Rounded.DeliveryDining
    "local_cafe" -> Icons.Rounded.LocalCafe
    "shopping_basket" -> Icons.Rounded.ShoppingBasket
    "store" -> Icons.Rounded.Store
    "eco" -> Icons.Rounded.Eco
    "shopping_bag" -> Icons.Rounded.ShoppingBag
    "devices" -> Icons.Rounded.Devices
    "checkroom" -> Icons.Rounded.Checkroom
    "chair" -> Icons.Rounded.Chair
    "directions_car" -> Icons.Rounded.DirectionsCar
    "local_gas_station" -> Icons.Rounded.LocalGasStation
    "local_taxi" -> Icons.Rounded.LocalTaxi
    "receipt_long" -> Icons.Rounded.ReceiptLong
    "bolt" -> Icons.Rounded.Bolt
    "wifi" -> Icons.Rounded.Wifi
    "home" -> Icons.Rounded.Home
    "local_hospital" -> Icons.Rounded.LocalHospital
    "medication" -> Icons.Rounded.Medication
    "school" -> Icons.Rounded.School
    "movie" -> Icons.Rounded.Movie
    "subscriptions" -> Icons.Rounded.Subscriptions
    "flight" -> Icons.Rounded.Flight
    "spa" -> Icons.Rounded.Spa
    "groups" -> Icons.Rounded.Groups
    "account_balance" -> Icons.Rounded.AccountBalance
    "trending_up" -> Icons.Rounded.TrendingUp
    "payments" -> Icons.Rounded.Payments
    "diamond" -> Icons.Rounded.Diamond
    "savings" -> Icons.Rounded.Savings
    "science" -> Icons.Rounded.Science
    "bakery_dining" -> Icons.Rounded.BakeryDining
    "set_meal" -> Icons.Rounded.SetMeal
    "water_drop" -> Icons.Rounded.WaterDrop
    "shield" -> Icons.Rounded.Shield
    "health_and_safety" -> Icons.Rounded.HealthAndSafety
    "verified_user" -> Icons.Rounded.VerifiedUser
    "local_fire_department" -> Icons.Rounded.LocalFireDepartment
    "smartphone" -> Icons.Rounded.Smartphone
    "tv" -> Icons.Rounded.Tv
    "location_city" -> Icons.Rounded.LocationCity
    "toll" -> Icons.Rounded.Toll
    "call" -> Icons.Rounded.Call
    "request_quote" -> Icons.Rounded.RequestQuote
    "gavel" -> Icons.Rounded.Gavel
    "calendar_month" -> Icons.Rounded.CalendarMonth
    else -> Icons.Rounded.Category
}

fun colorForKey(key: String?): Color = when (key) {
    "coral" -> CatCoral
    "emerald" -> CatEmerald
    "violet" -> CatViolet
    "cobalt" -> CatCobalt
    "amber" -> CatAmber
    "teal" -> CatTeal
    "rose" -> CatRose
    "indigo" -> CatIndigo
    "pink" -> CatPink
    "cyan" -> CatCyan
    "lime" -> CatLime
    "orange" -> CatOrange
    else -> CatSlate
}

val AvailableColorKeys = listOf(
    "emerald", "cobalt", "coral", "amber", "violet", "teal", "rose", "indigo", "pink", "cyan", "orange", "lime", "slate"
)

val AvailableIconKeys = listOf(
    "restaurant", "shopping_basket", "shopping_bag", "directions_car", "local_gas_station",
    "receipt_long", "bolt", "water_drop", "local_fire_department", "smartphone", "wifi", "tv",
    "location_city", "toll", "call", "shield", "health_and_safety", "verified_user",
    "home", "local_hospital", "school", "movie", "subscriptions", "flight", "spa", "groups",
    "account_balance", "calendar_month", "request_quote", "gavel", "diamond", "savings",
    "set_meal", "bakery_dining", "science", "devices", "checkroom", "category"
)

@Composable
fun PeriodSelectorRow(
    selected: PeriodFilter,
    onSelect: (PeriodFilter) -> Unit,
    modifier: Modifier = Modifier,
    customLabel: String? = null
) {
    val options = listOf(
        PeriodFilter.TODAY,
        PeriodFilter.YESTERDAY,
        PeriodFilter.THIS_WEEK,
        PeriodFilter.LAST_WEEK,
        PeriodFilter.THIS_MONTH,
        PeriodFilter.LAST_MONTH,
        PeriodFilter.THIS_YEAR,
        PeriodFilter.LAST_YEAR,
        PeriodFilter.CUSTOM
    )
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(options) { option ->
            val isSelected = option == selected
            Surface(
                onClick = { onSelect(option) },
                shape = RoundedCornerShape(50),
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = if (isSelected) 4.dp else 0.dp,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("period_${option.name.lowercase()}")
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (option == PeriodFilter.CUSTOM && !customLabel.isNullOrBlank()) customLabel else option.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}
