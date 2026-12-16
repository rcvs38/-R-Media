package com.rmedia.dashboard.ui.screens

import androidx.compose.ui.geometry.Offset

/**
 * Harita ekranının hedef ve rota verileri.
 * Koordinatlar 1000 x 600'lük sanal harita dünyasında tanımlıdır; Canvas bunları ekrana ölçekler.
 * SAHTE FRANKFURT VERİSİ YOK: Tüm hedefler kullanıcı seçimiyle (Ev, İş, Park, Sesli) veya
 * harici Google Maps / Waze uygulamalarıyla sağ panelde açılır.
 */
data class MapDestination(
    val key: String,
    val emoji: String,
    val chipLabel: String?,
    val title: String,
    val eta: String,
    val distance: String,
    val traffic: String,
    val externalQuery: String,
    val instruction: String,
    val route: List<Offset>,
    val isCustom: Boolean = false
) {
    val summary: String get() = "$eta · $distance · $traffic"
    val endPoint: Offset get() = route.last()
}

data class MapNavState(
    val destination: MapDestination = MapDestinations.defaultDestination,
    val navigating: Boolean = false
)

object MapDestinations {

    /** Sabit başlangıç noktası (sanal harita merkez-noktası). */
    val startPoint = Offset(500f, 300f)

    /** Varsayılan hedef: basit bir doğrusal rota (gerçek navigasyon Google Maps/Waze ile yapılır). */
    val defaultDestination = MapDestination(
        key = "default",
        emoji = "📍",
        chipLabel = null,
        title = "Hedef Seçin",
        eta = "—",
        distance = "—",
        traffic = "Google Maps / Waze butonlarından birini seçin",
        externalQuery = "",
        instruction = "Hedef seçin veya sesli ara",
        route = listOf(startPoint, Offset(500f, 100f)),
        isCustom = true
    )

    /** Kullanıcı "Ev" adresi kaydettiğinde kullanılacak hedef (rota basit). */
    fun homeAddress(address: String): MapDestination = MapDestination(
        key = "home",
        emoji = "🏠",
        chipLabel = "Ev",
        title = "Ev: $address",
        eta = "—",
        distance = "—",
        traffic = "Google Maps / Waze ile açılacak",
        externalQuery = address,
        instruction = "$address yönüne ilerleyin",
        route = listOf(startPoint, Offset(500f, 100f)),
        isCustom = true
    )

    /** Kullanıcı "İş" adresi kaydettiğinde kullanılacak hedef. */
    fun workAddress(address: String): MapDestination = MapDestination(
        key = "work",
        emoji = "🏢",
        chipLabel = "İş",
        title = "İş: $address",
        eta = "—",
        distance = "—",
        traffic = "Google Maps / Waze ile açılacak",
        externalQuery = address,
        instruction = "$address yönüne ilerleyin",
        route = listOf(startPoint, Offset(500f, 100f)),
        isCustom = true
    )

    /** Üstteki yatay kaydırılabilir kapsül butonlar: Ev, İş, Park (varsa), Havaalanı, Benzin. */
    val presets: List<MapDestination> = emptyList()

    fun byKey(key: String): MapDestination? = null

    /** Sesli komutla bulunan serbest hedef. */
    fun custom(title: String): MapDestination = MapDestination(
        key = "custom",
        emoji = "📍",
        chipLabel = null,
        title = title,
        eta = "—",
        distance = "—",
        traffic = "Google Maps / Waze ile açılacak",
        externalQuery = title,
        instruction = "$title yönüne ilerleyin",
        isCustom = true,
        route = listOf(startPoint, Offset(500f, 100f))
    )

    /** Bluetooth ayrıldığında kaydedilen park konumu. */
    fun parkingLocation(lat: Double, lng: Double, timestamp: Long): MapDestination {
        val timeAgo = (System.currentTimeMillis() - timestamp) / 60_000L
        val timeStr = when {
            timeAgo < 1 -> "az önce"
            timeAgo < 60 -> "$timeAgo dk önce"
            timeAgo < 24 * 60 -> "${timeAgo / 60} sa önce"
            else -> "${timeAgo / (24 * 60)} gn önce"
        }
        return MapDestination(
            key = "parking",
            emoji = "🚗",
            chipLabel = "🚗 Park",
            title = "Aracıma Yürü",
            eta = "—",
            distance = "—",
            traffic = "Park edildi: $timeStr",
            externalQuery = "$lat,$lng",
            instruction = "Park yerinize yürüyün",
            isCustom = true,
            route = listOf(startPoint, Offset(500f, 100f))
        )
    }
}
