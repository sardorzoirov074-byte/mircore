package com.v2ray.ang.ui.main

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.dto.entities.SubscriptionUsageInfo
import com.v2ray.ang.extension.toTrafficString
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.util.Utils
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/*
 * MIRCORE interfeysi: Asosiy (katta ulanish halqasi), Serverlar (v2rayNG ro'yxati) va Hisob.
 * Faqat haqiqiy ma'lumot ko'rsatiladi: ping - ulanish tekshiruvidan, trafik va qolgan kunlar -
 * obuna panelining Subscription-Userinfo sarlavhasidan.
 */

private val McBg = Color(0xFF071027)
private val McBgTop = Color(0xFF0B1840)
private val McCard = Color(0xFF0F1C3A)
private val McCardHi = Color(0xFF13254D)
private val McLine = Color(0xFF22305A)
private val McInk = Color(0xFFF5F1E8)
private val McMuted = Color(0xFFA9B4CC)
private val McTurq = Color(0xFF2CC4BB)
private val McBlue = Color(0xFF4F7BFF)
private val McViolet = Color(0xFF7B5CFF)
private val McSaffron = Color(0xFFF2B035)
private val McOnAccent = Color(0xFF0B1530)
private val McLapis = Color(0xFF14306E)

private const val BOT_URL = "https://t.me/miruzvpn_bot"

private enum class McTab(@StringRes val label: Int, @DrawableRes val icon: Int) {
    Home(R.string.mc_tab_home, R.drawable.ic_mc_home),
    Servers(R.string.mc_tab_servers, R.drawable.ic_mc_servers),
    Account(R.string.mc_tab_account, R.drawable.ic_mc_account)
}

/** Tanlangan server va uning obunasi haqidagi ma'lumot (faqat o'qish). */
private data class McInfo(
    val serverName: String?,
    val isAuto: Boolean,
    val usage: SubscriptionUsageInfo?,
    val hasServers: Boolean
)

private fun cleanName(raw: String): String {
    var s = raw.substringBefore("|").trim()
    s = s.replace(Regex("-tg\\d+_[A-Za-z0-9]+$"), "").trim()
    return s.ifEmpty { raw.trim() }
}

private fun loadInfo(selectedGuid: String?, hasGroups: Boolean): McInfo {
    val profile = selectedGuid?.let { runCatching { MmkvManager.decodeServerConfig(it) }.getOrNull() }
    val name = profile?.remarks?.let { cleanName(it) }
    val auto = name != null && (name.contains("Автоподбор", true) || name.contains("Avto", true) || name.contains("Auto", true))
    val subs = runCatching { MmkvManager.decodeSubscriptions() }.getOrDefault(emptyList())
    val own = profile?.subscriptionId?.takeIf { it.isNotEmpty() }
        ?.let { id -> subs.firstOrNull { it.guid == id }?.subscription?.usageInfo }
    val usage = own ?: subs.firstNotNullOfOrNull { it.subscription.usageInfo }
    return McInfo(name, auto, usage, hasGroups || profile != null)
}

private fun daysLeft(usage: SubscriptionUsageInfo?): Int? {
    val exp = usage?.expire ?: return null
    if (exp <= 0L) return null
    val ms = exp * 1000L - System.currentTimeMillis()
    return if (ms <= 0L) 0 else ((ms + 86_399_999L) / 86_400_000L).toInt()
}

private fun openLink(context: Context, url: String) = Utils.openUri(context, url)

@Composable
fun MircoreRoot(
    mainViewModel: MainViewModel,
    onAction: (MainAction) -> Unit,
    onNavigate: (MainDestination) -> Unit,
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val current = McTab.entries[tab.coerceIn(0, McTab.entries.lastIndex)]

    Column(Modifier.fillMaxSize().background(McBg)) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (current) {
                McTab.Home -> McHome(mainViewModel, onAction, onNavigate) { tab = McTab.Servers.ordinal }
                McTab.Servers -> MainScreen(mainViewModel, onAction, onNavigate)
                McTab.Account -> McAccount(mainViewModel, onAction, onNavigate)
            }
        }
        NavigationBar(
            containerColor = McCard,
            tonalElevation = 0.dp,
            modifier = Modifier.border(1.dp, McLine, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
        ) {
            McTab.entries.forEach { t ->
                NavigationBarItem(
                    selected = t == current,
                    onClick = { tab = t.ordinal },
                    icon = { Icon(painterResource(t.icon), contentDescription = null) },
                    label = { Text(stringResource(t.label), fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = McTurq,
                        selectedTextColor = McTurq,
                        indicatorColor = McCardHi,
                        unselectedIconColor = McMuted,
                        unselectedTextColor = McMuted
                    )
                )
            }
        }
    }
}

@Composable
private fun McBackground(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawRect(Brush.verticalGradient(listOf(McBgTop, McBg)))
        val step = 22.dp.toPx()
        val r = 1.1.dp.toPx()
        var y = step / 2
        while (y < size.height * 0.55f) {
            var x = step / 2
            while (x < size.width) {
                val dx = (x - size.width / 2) / size.width
                val dy = (y - size.height * 0.28f) / size.height
                val a = (0.22f - (dx * dx + dy * dy) * 0.9f).coerceIn(0f, 0.22f)
                if (a > 0.01f) drawCircle(McBlue.copy(alpha = a), r, Offset(x, y))
                x += step
            }
            y += step
        }
    }
}

@Composable
private fun McHeader(onNavigate: (MainDestination) -> Unit) {
    val context = LocalContext.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(52.dp).clip(RoundedCornerShape(16.dp))
                .background(Brush.linearGradient(listOf(McLapis, Color(0xFF1C3D85))))
                .border(1.dp, McLine, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Image(painterResource(R.drawable.ic_mc_logo), contentDescription = null, modifier = Modifier.size(36.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = McInk)) { append("MIRCORE ") }
                    withStyle(SpanStyle(color = McTurq)) { append("VPN") }
                },
                fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1
            )
            Text(stringResource(R.string.mc_tagline), color = McMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        McRoundIcon(R.drawable.ic_mc_support, stringResource(R.string.mc_menu_support)) { openLink(context, BOT_URL) }
        Spacer(Modifier.width(10.dp))
        McRoundIcon(R.drawable.ic_settings_24dp, stringResource(R.string.title_settings)) { onNavigate(MainDestination.Settings) }
    }
}

@Composable
private fun McRoundIcon(@DrawableRes icon: Int, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(McCard).border(1.dp, McLine, CircleShape)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(icon), contentDescription = label, tint = McInk, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun McHome(
    mainViewModel: MainViewModel,
    onAction: (MainAction) -> Unit,
    onNavigate: (MainDestination) -> Unit,
    openServers: () -> Unit,
) {
    val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val running = uiState.isRunning
    val info = remember(uiState.selectedGuid, uiState.groups, running) {
        loadInfo(uiState.selectedGuid, uiState.groups.isNotEmpty())
    }
    val ping = (uiState.status as? MainStatus.ConnectionTest)?.result?.delayMillis?.takeIf { it > 0L }

    LaunchedEffect(running) {
        if (running) {
            delay(1500)
            onAction(MainAction.TestCurrentServer)
        }
    }

    Box(Modifier.fillMaxSize()) {
        McBackground(Modifier.fillMaxSize())
        Column(
            Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            McHeader(onNavigate)
            if (!info.hasServers) {
                McWelcome(onAction)
                return@Column
            }
            Spacer(Modifier.height(18.dp))
            McConnectRing(running) { onAction(MainAction.ToggleService) }
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(if (running) R.string.mc_tap_to_disconnect else R.string.mc_tap_to_connect),
                color = McMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(22.dp))

            // Server kartasi
            Row(
                Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp))
                    .background(McCard).border(1.dp, McLine, RoundedCornerShape(28.dp))
                    .clickable(role = Role.Button, onClick = openServers).padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(McCardHi),
                    contentAlignment = Alignment.Center
                ) {
                    Image(painterResource(R.drawable.ic_mc_logo), contentDescription = null, modifier = Modifier.size(28.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        info.serverName ?: stringResource(R.string.mc_no_server),
                        color = McInk, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        stringResource(if (info.isAuto) R.string.mc_recommended else R.string.mc_change_server),
                        color = if (info.isAuto) McTurq else McMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                    )
                }
                Icon(painterResource(R.drawable.ic_mc_chevron), contentDescription = null, tint = McMuted)
            }
            Spacer(Modifier.height(12.dp))

            // Ko'rsatkichlar: ping, trafik, qolgan kunlar
            val days = daysLeft(info.usage)
            Row(
                Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(McCard).border(1.dp, McLine, RoundedCornerShape(24.dp)).padding(vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                McStat(Modifier.weight(1f), R.drawable.ic_mc_speed, McTurq, ping?.let { "$it ms" } ?: "—", stringResource(R.string.mc_ping))
                McDivider()
                McStat(Modifier.weight(1f), R.drawable.ic_mc_data, McBlue, info.usage?.used?.toTrafficString() ?: "—", stringResource(R.string.mc_traffic))
                McDivider()
                McStat(
                    Modifier.weight(1f), R.drawable.ic_mc_calendar, McViolet,
                    days?.let { stringResource(R.string.mc_days_short, it) } ?: if (info.usage != null) "∞" else "—",
                    stringResource(R.string.mc_days_left)
                )
            }
            Spacer(Modifier.height(12.dp))

            // Himoya banneri
            Row(
                Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            if (running) listOf(Color(0xFF14306E), Color(0xFF3B2A8C)) else listOf(McCard, McCardHi)
                        )
                    )
                    .border(1.dp, McLine, RoundedCornerShape(24.dp)).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painterResource(R.drawable.ic_mc_shield), contentDescription = null,
                    tint = if (running) McTurq else McMuted, modifier = Modifier.size(40.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(if (running) R.string.mc_protected_title else R.string.mc_unprotected_title),
                        color = McInk, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp
                    )
                    Text(
                        stringResource(if (running) R.string.mc_protected_sub else R.string.mc_unprotected_sub),
                        color = McMuted, fontSize = 12.sp
                    )
                }
                Spacer(Modifier.width(8.dp))
                McPill(stringResource(R.string.mc_renew), R.drawable.ic_mc_crown) { openLink(context, BOT_URL) }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun McDivider() {
    Box(Modifier.width(1.dp).height(40.dp).background(McLine))
}

@Composable
private fun McStat(modifier: Modifier, @DrawableRes icon: Int, tint: Color, value: String, label: String) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(6.dp))
        Text(value, color = McInk, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, maxLines = 1)
        Text(label, color = McMuted, fontSize = 12.sp, maxLines = 1)
    }
}

@Composable
private fun McPill(text: String, @DrawableRes icon: Int?, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(999.dp)).background(McSaffron)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(painterResource(icon), contentDescription = null, tint = McOnAccent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, color = McOnAccent, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, maxLines = 1)
    }
}

@Composable
private fun McConnectRing(running: Boolean, onClick: () -> Unit) {
    val transition = rememberInfiniteTransition(label = "ring")
    val angle by transition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(if (running) 6000 else 14000, easing = LinearEasing)),
        label = "angle"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.55f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Reverse),
        label = "pulse"
    )
    val glow = if (running) McTurq else McBlue
    Box(
        Modifier.size(270.dp).clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val c = center
            val outer = size.minDimension / 2
            drawCircle(
                Brush.radialGradient(
                    listOf(glow.copy(alpha = 0.30f * pulse), glow.copy(alpha = 0.08f), Color.Transparent),
                    center = c, radius = outer
                ),
                radius = outer, center = c
            )
            drawCircle(McLine.copy(alpha = 0.6f), radius = outer * 0.86f, center = c, style = Stroke(1.dp.toPx()))
            drawCircle(
                Brush.radialGradient(listOf(Color(0xFF14234F), Color(0xFF0A1330)), center = c, radius = outer * 0.70f),
                radius = outer * 0.70f, center = c
            )
        }
        Canvas(Modifier.size(200.dp).rotate(angle)) {
            val stroke = 9.dp.toPx()
            drawCircle(
                Brush.sweepGradient(
                    if (running) listOf(McTurq, McBlue, McViolet, McTurq)
                    else listOf(McBlue.copy(alpha = 0.9f), McViolet.copy(alpha = 0.7f), McBlue.copy(alpha = 0.25f), McBlue.copy(alpha = 0.9f))
                ),
                radius = size.minDimension / 2 - stroke, style = Stroke(stroke)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                painterResource(R.drawable.ic_mc_power), contentDescription = null,
                tint = if (running) McTurq else McInk, modifier = Modifier.size(60.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(if (running) R.string.mc_connected else R.string.mc_connect),
                color = if (running) McTurq else McInk, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp
            )
        }
    }
}

@Composable
private fun McWelcome(onAction: (MainAction) -> Unit) {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(painterResource(R.drawable.ic_mc_logo), contentDescription = null, modifier = Modifier.size(150.dp))
        Spacer(Modifier.height(24.dp))
        Text(
            stringResource(R.string.mc_welcome_title), color = McInk, fontSize = 24.sp,
            fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.mc_welcome_text), color = McMuted, fontSize = 15.sp, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        McWideButton(stringResource(R.string.mc_get_in_bot), R.drawable.ic_telegram_24dp, primary = true) { openLink(context, BOT_URL) }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f)) {
                McWideButton(stringResource(R.string.mc_add_clipboard), R.drawable.ic_add_24dp, primary = false) { onAction(MainAction.ImportClipboard) }
            }
            Box(Modifier.weight(1f)) {
                McWideButton(stringResource(R.string.mc_add_qr), R.drawable.ic_scan_24dp, primary = false) { onAction(MainAction.ImportQRcode) }
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(stringResource(R.string.mc_free_trial), color = McSaffron, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
    }
}

@Composable
private fun McWideButton(text: String, @DrawableRes icon: Int, primary: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(999.dp))
            .background(if (primary) Brush.horizontalGradient(listOf(McBlue, McViolet)) else Brush.linearGradient(listOf(McCard, McCard)))
            .border(1.dp, if (primary) Color.Transparent else McLine, RoundedCornerShape(999.dp))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = McInk, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, color = McInk, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun McAccount(
    mainViewModel: MainViewModel,
    onAction: (MainAction) -> Unit,
    onNavigate: (MainDestination) -> Unit,
) {
    val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val info = remember(uiState.selectedGuid, uiState.groups) {
        loadInfo(uiState.selectedGuid, uiState.groups.isNotEmpty())
    }
    val usage = info.usage
    val days = daysLeft(usage)

    Column(
        Modifier.fillMaxSize().background(McBg).statusBarsPadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.mc_tab_account), color = McInk, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(16.dp))

        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                .background(Brush.linearGradient(listOf(McLapis, Color(0xFF2A2F8C))))
                .padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                McDaysRing(days)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    val title = when {
                        usage == null -> stringResource(R.string.mc_sub_none)
                        days == 0 -> stringResource(R.string.mc_sub_expired)
                        else -> stringResource(R.string.mc_sub_active)
                    }
                    Text(title, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                    if (usage != null && usage.expire > 0L) {
                        val date = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date(usage.expire * 1000L))
                        Text(stringResource(R.string.mc_sub_until, date), color = Color(0xFFDCE6F7), fontSize = 14.sp)
                    }
                    if (usage != null) {
                        val total = if (usage.total > 0L) usage.total.toTrafficString() else stringResource(R.string.mc_unlimited)
                        Text(
                            stringResource(R.string.mc_traffic_used, usage.used.toTrafficString(), total),
                            color = Color(0xFFDCE6F7), fontSize = 14.sp
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                McPill(stringResource(R.string.mc_renew), R.drawable.ic_mc_crown) { openLink(context, BOT_URL) }
                Row(
                    Modifier.clip(RoundedCornerShape(999.dp)).background(Color(0x33FFFFFF))
                        .clickable(role = Role.Button) { onAction(MainAction.UpdateSubscriptions) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(painterResource(R.drawable.ic_mc_refresh), contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.mc_update_sub), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(McCard)
                .border(1.dp, McLine, RoundedCornerShape(20.dp))
        ) {
            McMenuRow(R.drawable.ic_subscriptions_24dp, stringResource(R.string.title_sub_setting)) { onNavigate(MainDestination.Subscriptions) }
            McMenuRow(R.drawable.ic_per_apps_24dp, stringResource(R.string.per_app_proxy_settings)) { onNavigate(MainDestination.PerAppProxy) }
            McMenuRow(R.drawable.ic_routing_24dp, stringResource(R.string.routing_settings_title)) { onNavigate(MainDestination.Routing) }
            McMenuRow(R.drawable.ic_settings_24dp, stringResource(R.string.title_settings)) { onNavigate(MainDestination.Settings) }
        }
        Spacer(Modifier.height(12.dp))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(McCard)
                .border(1.dp, McLine, RoundedCornerShape(20.dp))
        ) {
            McMenuRow(R.drawable.ic_mc_support, stringResource(R.string.mc_menu_support)) { openLink(context, BOT_URL) }
            McMenuRow(R.drawable.ic_telegram_24dp, stringResource(R.string.mc_menu_channel)) { openLink(context, AppConfig.TG_CHANNEL_URL) }
            McMenuRow(R.drawable.ic_about_24dp, stringResource(R.string.title_about)) { onNavigate(MainDestination.About) }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun McDaysRing(days: Int?) {
    val frac = when {
        days == null -> 1f
        else -> (days / 30f).coerceIn(0f, 1f)
    }
    Box(Modifier.size(84.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 8.dp.toPx()
            drawCircle(Color(0xFF1C3D85), radius = size.minDimension / 2 - stroke / 2, style = Stroke(stroke))
            drawArc(
                color = McTurq, startAngle = -90f, sweepAngle = 360f * frac, useCenter = false,
                topLeft = Offset(stroke / 2, stroke / 2),
                size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke),
                style = Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(days?.toString() ?: "∞", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
            Text(stringResource(R.string.mc_days_left), color = Color(0xFFDCE6F7), fontSize = 9.sp, maxLines = 1)
        }
    }
}

@Composable
private fun McMenuRow(@DrawableRes icon: Int, text: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = McTurq, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(text, color = McInk, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Icon(painterResource(R.drawable.ic_mc_chevron), contentDescription = null, tint = McMuted, modifier = Modifier.size(18.dp))
    }
}
