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
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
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
import com.v2ray.ang.core.McRouting
import com.v2ray.ang.dto.entities.SubscriptionUsageInfo
import com.v2ray.ang.extension.toTrafficString
import com.v2ray.ang.handler.AppLocaleManager
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.util.Utils
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/*
 * MIRCORE interfeysi: Asosiy (katta ulanish halqasi), Serverlar, Hisob va birinchi ochilish ekrani.
 * Faqat haqiqiy ma'lumot: ping - ulanish tekshiruvidan, trafik va qolgan kunlar - obuna panelining
 * Subscription-Userinfo sarlavhasidan.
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
private val McGreen = Color(0xFF3DDC97)
private val McSaffron = Color(0xFFF2B035)
private val McOnAccent = Color(0xFF0B1530)
private val McLapis = Color(0xFF14306E)
private val McRed = Color(0xFFFF7A6E)
private val McIdle = Color(0xFF4A5672)

private val McCtaBrush = Brush.horizontalGradient(listOf(Color(0xFF3EE6C8), Color(0xFF39A8FF), Color(0xFF6C63FF)))
private val McGreenBrush = Brush.horizontalGradient(listOf(Color(0xFF3DDC97), Color(0xFF2CC4BB)))

private const val BOT_URL = "https://t.me/miruzvpn_bot"
private val LANGS = listOf("uz" to "O'zbekcha", "ru" to "Русский", "en" to "English")

private enum class McTab(@StringRes val label: Int, @DrawableRes val icon: Int) {
    Home(R.string.mc_tab_home, R.drawable.ic_mc_home),
    Servers(R.string.mc_tab_servers, R.drawable.ic_mc_servers),
    Account(R.string.mc_tab_account, R.drawable.ic_mc_account)
}

private data class McInfo(
    val serverName: String?,
    val serverFlag: String?,
    val isAuto: Boolean,
    val usage: SubscriptionUsageInfo?
)

private fun isRegional(cp: Int) = cp in 0x1F1E6..0x1F1FF

/** "🇩🇪 Германия-tg123_ab|⏳..." -> ("🇩🇪", "Германия") */
private fun splitName(raw: String): Pair<String?, String> {
    var s = raw.substringBefore("|").trim()
    s = s.replace(Regex("-tg\\d+_[A-Za-z0-9]+$"), "").trim()
    if (s.length >= 4) {
        val a = s.codePointAt(0)
        val la = Character.charCount(a)
        val b = s.codePointAt(la)
        if (isRegional(a) && isRegional(b)) {
            val end = la + Character.charCount(b)
            val rest = s.substring(end).trim()
            return s.substring(0, end) to rest.ifEmpty { s }
        }
    }
    return null to s.ifEmpty { raw.trim() }
}

private fun isAutoName(name: String): Boolean =
    name.contains("Автоподбор", true) || name.contains("Avto", true) || name.contains("Auto", true)

private fun loadInfo(selectedGuid: String?): McInfo {
    val profile = selectedGuid?.let { runCatching { MmkvManager.decodeServerConfig(it) }.getOrNull() }
    val split = profile?.remarks?.let { splitName(it) }
    val subs = runCatching { MmkvManager.decodeSubscriptions() }.getOrDefault(emptyList())
    val own = profile?.subscriptionId?.takeIf { it.isNotEmpty() }
        ?.let { id -> subs.firstOrNull { it.guid == id }?.subscription?.usageInfo }
    val usage = own ?: subs.firstNotNullOfOrNull { it.subscription.usageInfo }
    val name = split?.second
    return McInfo(name, split?.first, name != null && isAutoName(name), usage)
}

private fun daysLeft(usage: SubscriptionUsageInfo?): Int? {
    val exp = usage?.expire ?: return null
    if (exp <= 0L) return null
    val ms = exp * 1000L - System.currentTimeMillis()
    return if (ms <= 0L) 0 else ((ms + 86_399_999L) / 86_400_000L).toInt()
}

private fun currentLang(): String = MmkvManager.decodeSettingsString(AppConfig.PREF_LANGUAGE) ?: "uz"

private fun openLink(context: Context, url: String) = Utils.openUri(context, url)

// ---------------------------------------------------------------- root

@Composable
fun MircoreRoot(
    mainViewModel: MainViewModel,
    onAction: (MainAction) -> Unit,
    onNavigate: (MainDestination) -> Unit,
) {
    val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val current = McTab.entries[tab.coerceIn(0, McTab.entries.lastIndex)]
    // Guruhlar yuklanguncha birinchi ochilish ekrani "miltillamasin": saqlangan serverlar ham tekshiriladi.
    val stored = remember(uiState.groups) {
        runCatching { MmkvManager.decodeAllServerList().isNotEmpty() }.getOrDefault(false)
    }
    val hasServers = uiState.groups.isNotEmpty() || uiState.selectedGuid != null || stored

    if (!hasServers) {
        McOnboarding(onAction)
        return
    }

    Column(Modifier.fillMaxSize().background(McBg)) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (current) {
                McTab.Home -> McHome(mainViewModel, onAction, onNavigate) { tab = McTab.Servers.ordinal }
                McTab.Servers -> McServers(mainViewModel, onAction, onNavigate)
                McTab.Account -> McAccount(mainViewModel, onAction, onNavigate)
            }
        }
        NavigationBar(
            containerColor = McCard,
            tonalElevation = 0.dp,
            modifier = Modifier
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .border(1.dp, McLine, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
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

// ---------------------------------------------------------------- shared pieces

@Composable
private fun McBackground(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawRect(Brush.verticalGradient(listOf(McBgTop, McBg)))
        val step = 22.dp.toPx()
        val r = 1.1.dp.toPx()
        var y = step / 2
        while (y < size.height * 0.6f) {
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
private fun McScreenTitle(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(start = 20.dp, end = 12.dp, top = 18.dp, bottom = 14.dp)) {
        Text(title, color = McInk, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(4.dp))
        Text(subtitle, color = McMuted, fontSize = 14.sp)
    }
}

@Composable
private fun McRoundIcon(@DrawableRes icon: Int, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(McCard).border(1.dp, McLine, CircleShape)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(icon), contentDescription = label, tint = McInk, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun McFlagBox(flag: String?, auto: Boolean, boxSize: Int = 44) {
    Box(
        Modifier.size(boxSize.dp).clip(RoundedCornerShape(12.dp)).background(McCardHi),
        contentAlignment = Alignment.Center
    ) {
        when {
            auto -> Icon(
                painterResource(R.drawable.ic_mc_rocket), contentDescription = null, tint = McTurq,
                modifier = Modifier.size((boxSize * 0.55f).dp)
            )
            flag != null -> Text(flag, fontSize = (boxSize * 0.5f).sp)
            else -> Image(
                painterResource(R.drawable.ic_mc_logo), contentDescription = null,
                modifier = Modifier.size((boxSize * 0.62f).dp)
            )
        }
    }
}

@Composable
private fun McGradientButton(text: String, @DrawableRes icon: Int?, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(999.dp)).background(McCtaBrush)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(painterResource(icon), contentDescription = null, tint = McOnAccent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(text, color = McOnAccent, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun McOutlineButton(text: String, @DrawableRes icon: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.height(52.dp).clip(RoundedCornerShape(999.dp)).background(McCard)
            .border(1.dp, McLine, RoundedCornerShape(999.dp))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = McInk, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, color = McInk, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun McRadio(selected: Boolean) {
    Box(
        Modifier.size(22.dp).clip(CircleShape).border(2.dp, if (selected) McTurq else McIdle, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (selected) Box(Modifier.size(12.dp).clip(CircleShape).background(McTurq))
    }
}

@Composable
private fun McSignal(delayMs: Long) {
    val color = when {
        delayMs < 0L -> McRed
        delayMs == 0L -> McIdle
        else -> McTurq
    }
    val bars = when {
        delayMs <= 0L -> 3
        delayMs < 150L -> 3
        delayMs < 400L -> 2
        else -> 1
    }
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        listOf(6, 10, 14).forEachIndexed { i, h ->
            Box(
                Modifier.width(4.dp).height(h.dp).clip(RoundedCornerShape(2.dp))
                    .background(if (i < bars) color else McLine)
            )
        }
    }
}

@Composable
private fun McCardColumn(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(McCard)
            .border(1.dp, McLine, RoundedCornerShape(22.dp))
    ) { content() }
}

// ---------------------------------------------------------------- home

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
    val info = remember(uiState.selectedGuid, uiState.groups, running) { loadInfo(uiState.selectedGuid) }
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
            // Sarlavha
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

            Spacer(Modifier.height(14.dp))
            McConnectRing(running) { onAction(MainAction.ToggleService) }
            Spacer(Modifier.height(10.dp))

            // Holat belgisi
            val dot = when {
                running && ping != null -> McGreen
                running -> McSaffron
                else -> Color(0xFF6E7FA6)
            }
            val statusText = stringResource(
                when {
                    running && ping != null -> R.string.mc_status_stable
                    running -> R.string.mc_status_checking
                    else -> R.string.mc_status_off
                }
            )
            Row(
                Modifier.clip(RoundedCornerShape(999.dp)).background(McCard).border(1.dp, McLine, RoundedCornerShape(999.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(dot))
                Spacer(Modifier.width(8.dp))
                Text(statusText, color = McInk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(18.dp))

            // Server kartasi
            Row(
                Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp))
                    .background(McCard).border(1.dp, McLine, RoundedCornerShape(28.dp))
                    .clickable(role = Role.Button, onClick = openServers).padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                McFlagBox(info.serverFlag, info.isAuto)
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

            // Ko'rsatkichlar
            val days = daysLeft(info.usage)
            Row(
                Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(McCard).border(1.dp, McLine, RoundedCornerShape(24.dp)).padding(vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                McStat(Modifier.weight(1f), R.drawable.ic_mc_speed, McTurq, stringResource(R.string.mc_ping), ping?.let { "$it ms" } ?: "—")
                Box(Modifier.width(1.dp).height(44.dp).background(McLine))
                McStat(Modifier.weight(1f), R.drawable.ic_mc_data, McGreen, stringResource(R.string.mc_traffic), info.usage?.used?.toTrafficString() ?: "—")
                Box(Modifier.width(1.dp).height(44.dp).background(McLine))
                McStat(
                    Modifier.weight(1f), R.drawable.ic_mc_calendar, McViolet, stringResource(R.string.mc_days_left),
                    days?.let { stringResource(R.string.mc_days_short, it) } ?: if (info.usage != null) "∞" else "—"
                )
            }
            Spacer(Modifier.height(12.dp))

            // Himoya banneri
            Row(
                Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            if (running) listOf(Color(0xFF0E3B4A), McLapis) else listOf(McCard, McCardHi)
                        )
                    )
                    .border(1.dp, if (running) McTurq.copy(alpha = 0.5f) else McLine, RoundedCornerShape(24.dp))
                    .padding(16.dp),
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
                Row(
                    Modifier.clip(RoundedCornerShape(999.dp)).background(McGreenBrush)
                        .clickable(role = Role.Button) { openLink(context, BOT_URL) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(painterResource(R.drawable.ic_mc_crown), contentDescription = null, tint = McOnAccent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.mc_renew), color = McOnAccent, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, maxLines = 1)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun McStat(modifier: Modifier, @DrawableRes icon: Int, tint: Color, label: String, value: String) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(6.dp))
        Text(label, color = McMuted, fontSize = 12.sp, maxLines = 1)
        Text(value, color = McInk, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, maxLines = 1)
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
        Modifier.size(270.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val c = center
            val outer = size.minDimension / 2
            drawCircle(
                Brush.radialGradient(
                    listOf(glow.copy(alpha = 0.32f * pulse), glow.copy(alpha = 0.08f), Color.Transparent),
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
        Canvas(Modifier.size(206.dp).rotate(angle)) {
            val stroke = 10.dp.toPx()
            drawCircle(
                Brush.sweepGradient(
                    if (running) listOf(Color(0xFF3EE6C8), McBlue, McViolet, Color(0xFF3EE6C8))
                    else listOf(Color(0xFF3EE6C8), McBlue, McBlue.copy(alpha = 0.25f), Color(0xFF3EE6C8))
                ),
                radius = size.minDimension / 2 - stroke, style = Stroke(stroke)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                painterResource(R.drawable.ic_mc_power), contentDescription = null,
                tint = if (running) McTurq else McInk, modifier = Modifier.size(64.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(if (running) R.string.mc_connected else R.string.mc_connect),
                color = if (running) McTurq else McInk, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp
            )
        }
    }
}

// ---------------------------------------------------------------- servers

@Composable
private fun McServers(
    mainViewModel: MainViewModel,
    onAction: (MainAction) -> Unit,
    onNavigate: (MainDestination) -> Unit,
) {
    var advanced by rememberSaveable { mutableStateOf(false) }
    if (advanced) {
        // Kengaytirilgan rejim: v2rayNG'ning to'liq ro'yxati (tahrirlash, eksport va h.k.)
        Box(Modifier.fillMaxSize()) {
            MainScreen(mainViewModel, onAction, onNavigate)
            Text(
                stringResource(R.string.mc_simple), color = McOnAccent, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp)
                    .clip(RoundedCornerShape(999.dp)).background(McTurq)
                    .clickable(role = Role.Button) { advanced = false }
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            )
        }
        return
    }

    val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()
    val groups = uiState.groups
    val groupId = uiState.selectedGroupId.ifEmpty { groups.firstOrNull()?.id.orEmpty() }
    val groupFlow = remember(groupId) { mainViewModel.serverGroupState(groupId) }
    val groupState by groupFlow.collectAsStateWithLifecycle()
    val rows = groupState.rows
    val selected = uiState.selectedGuid
    var autoTested by rememberSaveable { mutableStateOf(false) }

    // Birinchi ochilishda tezliklarni bir marta avtomatik tekshirish
    LaunchedEffect(rows.size) {
        if (!autoTested && rows.isNotEmpty() && rows.all { it.testDelayMillis == 0L }) {
            autoTested = true
            onAction(MainAction.TestRealAllServers)
        }
    }

    val auto = rows.firstOrNull { isAutoName(splitName(it.remarks).second) }
    val others = rows.filter { it !== auto }

    Column(Modifier.fillMaxSize().background(McBg).statusBarsPadding().verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            McScreenTitle(stringResource(R.string.mc_tab_servers), stringResource(R.string.mc_servers_sub), Modifier.weight(1f))
            McRoundIcon(R.drawable.ic_mc_refresh, stringResource(R.string.mc_test_servers)) { onAction(MainAction.TestRealAllServers) }
            Spacer(Modifier.width(8.dp))
            McRoundIcon(R.drawable.ic_mc_tune, stringResource(R.string.mc_advanced)) { advanced = true }
            Spacer(Modifier.width(16.dp))
        }

        if (groups.size > 1) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                groups.forEach { g ->
                    val on = g.id == groupId
                    Text(
                        g.remarks.ifEmpty { "—" },
                        color = if (on) McOnAccent else McInk, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1,
                        modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(if (on) McTurq else McCard)
                            .clickable(role = Role.Button) { onAction(MainAction.SelectGroup(g.id)) }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        if (auto != null) {
            val on = auto.guid == selected
            Row(
                Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF0E3B4A), McCardHi)))
                    .border(if (on) 2.dp else 1.dp, if (on) McTurq else McLine, RoundedCornerShape(24.dp))
                    .clickable(role = Role.Button) { onAction(MainAction.SelectServer(auto.guid)) }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(48.dp).clip(CircleShape).background(McTurq.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_mc_rocket), contentDescription = null, tint = McTurq, modifier = Modifier.size(26.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.mc_auto_title), color = McInk, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(R.string.mc_auto_badge), color = McOnAccent, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp,
                            modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(McSaffron).padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.mc_auto_desc), color = McMuted, fontSize = 12.sp, lineHeight = 16.sp)
                }
                Spacer(Modifier.width(10.dp))
                McRadio(on)
            }
            Spacer(Modifier.height(16.dp))
        }

        Text(
            stringResource(R.string.mc_countries), color = McInk, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
        Spacer(Modifier.height(8.dp))

        val seen = HashMap<String, Int>()
        others.forEach { row ->
            val (flag, base) = splitName(row.remarks)
            val n = (seen[base] ?: 0) + 1
            seen[base] = n
            val name = if (n > 1) "$base · $n" else base
            val on = row.guid == selected
            val delayMs = row.testDelayMillis
            Row(
                Modifier.padding(horizontal = 20.dp, vertical = 5.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp))
                    .background(McCard).border(if (on) 2.dp else 1.dp, if (on) McTurq else McLine, RoundedCornerShape(20.dp))
                    .clickable(role = Role.Button) { onAction(MainAction.SelectServer(row.guid)) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                McFlagBox(flag, false, 40)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(name, color = McInk, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(row.typeDescription, color = McMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                McSignal(delayMs)
                Spacer(Modifier.width(8.dp))
                Text(
                    when {
                        delayMs > 0L -> "$delayMs ms"
                        delayMs < 0L -> "✕"
                        else -> "—"
                    },
                    color = if (delayMs < 0L) McRed else McInk, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                    textAlign = TextAlign.End, maxLines = 1, modifier = Modifier.width(60.dp)
                )
                Spacer(Modifier.width(8.dp))
                McRadio(on)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ---------------------------------------------------------------- account

@Composable
private fun McAccount(
    mainViewModel: MainViewModel,
    onAction: (MainAction) -> Unit,
    onNavigate: (MainDestination) -> Unit,
) {
    val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val info = remember(uiState.selectedGuid, uiState.groups) { loadInfo(uiState.selectedGuid) }
    val usage = info.usage
    val days = daysLeft(usage)
    val running = uiState.isRunning
    var showLang by remember { mutableStateOf(false) }

    var ruDirect by remember { mutableStateOf(McRouting.enabled()) }
    var autoConnect by remember { mutableStateOf(MmkvManager.decodeSettingsBool(AppConfig.PREF_IS_BOOTED, false)) }
    var mobileMode by remember { mutableStateOf(MmkvManager.decodeSettingsBool(AppConfig.PREF_FRAGMENT_ENABLED, false)) }

    val langCode = currentLang()
    val langName = LANGS.firstOrNull { it.first == langCode }?.second ?: stringResource(R.string.mc_lang_system)

    if (showLang) {
        AlertDialog(
            onDismissRequest = { showLang = false },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showLang = false }) { Text(stringResource(R.string.action_cancel)) } },
            title = { Text(stringResource(R.string.title_language)) },
            text = {
                Column {
                    LANGS.forEach { (code, label) ->
                        Text(
                            label, fontSize = 17.sp,
                            fontWeight = if (code == langCode) FontWeight.ExtraBold else FontWeight.Normal,
                            modifier = Modifier.fillMaxWidth()
                                .clickable(role = Role.Button) {
                                    showLang = false
                                    AppLocaleManager.setApplicationLanguage(code)
                                }
                                .padding(vertical = 12.dp)
                        )
                    }
                }
            }
        )
    }

    Column(Modifier.fillMaxSize().background(McBg).statusBarsPadding().verticalScroll(rememberScrollState())) {
        McScreenTitle(stringResource(R.string.mc_tab_account), stringResource(R.string.mc_account_sub), Modifier.fillMaxWidth())

        Column(Modifier.padding(horizontal = 20.dp)) {
            // Obuna kartasi
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(McLapis, Color(0xFF233C9E))))
                    .border(1.dp, McLine, RoundedCornerShape(24.dp)).padding(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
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
                            color = McTurq, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                val updateLabel = stringResource(R.string.mc_update_sub)
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(Color(0x22FFFFFF))
                        .clickable(role = Role.Button, onClickLabel = updateLabel) { onAction(MainAction.UpdateSubscriptions) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(painterResource(R.drawable.ic_mc_refresh), contentDescription = updateLabel, tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.height(12.dp))
            McGradientButton(stringResource(R.string.mc_renew_price), R.drawable.ic_mc_crown) { openLink(context, BOT_URL) }
            Spacer(Modifier.height(14.dp))

            // Kalitlar
            McCardColumn {
                McToggleRow(R.drawable.ic_mc_shield, stringResource(R.string.mc_ru_direct_title), stringResource(R.string.mc_ru_direct_sub), ruDirect) {
                    ruDirect = it
                    MmkvManager.encodeSettings(McRouting.PREF_RU_DIRECT, it)
                    if (running) onAction(MainAction.RestartService)
                }
                McRowDivider()
                McToggleRow(R.drawable.ic_mc_car, stringResource(R.string.mc_autoconnect_title), stringResource(R.string.mc_autoconnect_sub), autoConnect) {
                    autoConnect = it
                    MmkvManager.encodeSettings(AppConfig.PREF_IS_BOOTED, it)
                }
                McRowDivider()
                McToggleRow(R.drawable.ic_mc_phone, stringResource(R.string.mc_mobile_title), stringResource(R.string.mc_mobile_sub), mobileMode) {
                    mobileMode = it
                    MmkvManager.encodeSettings(AppConfig.PREF_FRAGMENT_ENABLED, it)
                    if (running) onAction(MainAction.RestartService)
                }
            }
            Spacer(Modifier.height(14.dp))

            McCardColumn {
                McMenuRow(R.drawable.ic_mc_gift, stringResource(R.string.mc_invite), badge = stringResource(R.string.mc_invite_badge)) { openLink(context, BOT_URL) }
                McRowDivider()
                McMenuRow(R.drawable.ic_mc_support, stringResource(R.string.mc_support_uz)) { openLink(context, BOT_URL) }
                McRowDivider()
                McMenuRow(R.drawable.ic_mc_globe, stringResource(R.string.title_language), value = langName) { showLang = true }
            }
            Spacer(Modifier.height(18.dp))

            Text(
                stringResource(R.string.mc_more), color = McMuted, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
            )
            McCardColumn {
                McMenuRow(R.drawable.ic_subscriptions_24dp, stringResource(R.string.title_sub_setting)) { onNavigate(MainDestination.Subscriptions) }
                McRowDivider()
                McMenuRow(R.drawable.ic_per_apps_24dp, stringResource(R.string.per_app_proxy_settings)) { onNavigate(MainDestination.PerAppProxy) }
                McRowDivider()
                McMenuRow(R.drawable.ic_routing_24dp, stringResource(R.string.routing_settings_title)) { onNavigate(MainDestination.Routing) }
                McRowDivider()
                McMenuRow(R.drawable.ic_settings_24dp, stringResource(R.string.title_settings)) { onNavigate(MainDestination.Settings) }
                McRowDivider()
                McMenuRow(R.drawable.ic_telegram_24dp, stringResource(R.string.mc_menu_channel)) { openLink(context, AppConfig.TG_CHANNEL_URL) }
                McRowDivider()
                McMenuRow(R.drawable.ic_about_24dp, stringResource(R.string.title_about)) { onNavigate(MainDestination.About) }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun McRowDivider() {
    Box(Modifier.fillMaxWidth().padding(start = 52.dp).height(1.dp).background(McLine))
}

@Composable
private fun McToggleRow(@DrawableRes icon: Int, title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Switch) { onChange(!checked) }.padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = McTurq, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = McInk, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            Text(sub, color = McMuted, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = McTurq,
                checkedBorderColor = McTurq,
                uncheckedThumbColor = McMuted,
                uncheckedTrackColor = McCardHi,
                uncheckedBorderColor = McLine
            )
        )
    }
}

@Composable
private fun McMenuRow(@DrawableRes icon: Int, text: String, badge: String? = null, value: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = McTurq, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Text(text, color = McInk, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
        if (badge != null) {
            Text(
                badge, color = McOnAccent, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp,
                modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(McTurq).padding(horizontal = 10.dp, vertical = 4.dp)
            )
        } else {
            if (value != null) {
                Text(value, color = McMuted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(4.dp))
            }
            Icon(painterResource(R.drawable.ic_mc_chevron), contentDescription = null, tint = McMuted, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun McDaysRing(days: Int?) {
    val frac = if (days == null) 1f else (days / 30f).coerceIn(0f, 1f)
    Box(Modifier.size(88.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 9.dp.toPx()
            drawCircle(Color(0xFF1C3D85), radius = size.minDimension / 2 - stroke / 2, style = Stroke(stroke))
            drawArc(
                brush = Brush.sweepGradient(listOf(Color(0xFF3EE6C8), McBlue, Color(0xFF3EE6C8))),
                startAngle = -90f, sweepAngle = 360f * frac, useCenter = false,
                topLeft = Offset(stroke / 2, stroke / 2),
                size = Size(size.width - stroke, size.height - stroke),
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(days?.toString() ?: "∞", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp)
            Text(stringResource(R.string.mc_days_left), color = Color(0xFFDCE6F7), fontSize = 9.sp, maxLines = 1)
        }
    }
}

// ---------------------------------------------------------------- onboarding

@Composable
private fun McOnboarding(onAction: (MainAction) -> Unit) {
    val context = LocalContext.current
    val langCode = currentLang()
    Box(Modifier.fillMaxSize().background(McBg)) {
        // Sayyora yoyi va yorug'lik
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF0B1A4A), McBg)))
            val cx = size.width / 2
            val r = size.width * 1.1f
            val top = size.height * 0.40f
            val cy = top + r
            drawCircle(
                Brush.radialGradient(listOf(Color(0x664F7BFF), Color.Transparent), center = Offset(cx, top), radius = size.width * 0.8f),
                radius = size.width * 0.8f, center = Offset(cx, top)
            )
            drawCircle(
                Brush.verticalGradient(listOf(Color(0xFF1B4FD8), Color(0xFF0A1640), McBg), startY = top, endY = top + r * 0.45f),
                radius = r, center = Offset(cx, cy)
            )
            drawCircle(Color(0xFF7FC8FF).copy(alpha = 0.55f), radius = r, center = Offset(cx, cy), style = Stroke(2.dp.toPx()))
        }
        Column(
            Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(36.dp))
            Image(painterResource(R.drawable.ic_mc_logo), contentDescription = null, modifier = Modifier.size(110.dp))
            Spacer(Modifier.height(16.dp))
            Text("MIRCORE", color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
            Text(stringResource(R.string.mc_onboard_sub), color = Color(0xFFDCE6F7), fontSize = 16.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(120.dp))
            Text(
                stringResource(R.string.mc_welcome_title), color = McInk, fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.mc_onboard_text), color = McMuted, fontSize = 15.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(22.dp))
            McGradientButton(stringResource(R.string.mc_add_from_bot), R.drawable.ic_mc_send) { openLink(context, BOT_URL) }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                McOutlineButton(stringResource(R.string.mc_add_qr), R.drawable.ic_scan_24dp, Modifier.weight(1f)) { onAction(MainAction.ImportQRcode) }
                McOutlineButton(stringResource(R.string.mc_add_clipboard), R.drawable.ic_mc_paste, Modifier.weight(1f)) { onAction(MainAction.ImportClipboard) }
            }
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(McCard)
                    .border(1.dp, McLine, RoundedCornerShape(20.dp))
                    .clickable(role = Role.Button) { openLink(context, BOT_URL) }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.mc_free_trial), color = McOnAccent, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp,
                    modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(McSaffron).padding(horizontal = 12.dp, vertical = 6.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.mc_no_sub_q), color = McInk, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.mc_try_in_bot), color = McTurq, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                Icon(painterResource(R.drawable.ic_mc_chevron), contentDescription = null, tint = McMuted, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LANGS.forEach { (code, label) ->
                    val on = code == langCode
                    Text(
                        label, color = if (on) McOnAccent else McMuted, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                        modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(if (on) McInk else Color.Transparent)
                            .border(1.dp, if (on) Color.Transparent else McLine, RoundedCornerShape(999.dp))
                            .clickable(role = Role.Button) { AppLocaleManager.setApplicationLanguage(code) }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}
