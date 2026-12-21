package app.robfx.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.robfx.ConverterViewModel
import app.robfx.Sheet
import app.robfx.calc.Format
import app.robfx.data.Alert
import app.robfx.data.Currencies
import app.robfx.data.Currency
import app.robfx.data.ThemeMode
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.robfx.update.UpdateState
import app.robfx.ui.theme.Pal

/** The app's bottom sheet: full height, the theme's background, rounded top. Shared by every screen's sheets. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSheet(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val pal = Pal.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = pal.bg,
        contentColor = pal.text,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) { content() }
}

@Composable
fun Sheets(vm: ConverterViewModel, requestNotifications: () -> Unit) {
    val sheet by vm.sheet.collectAsState()
    if (sheet == Sheet.None) return
    val recents = vm.settings.collectAsState().value.recents
    AppSheet(onDismiss = vm::closeSheet) {
        when (sheet) {
            Sheet.FromPicker -> CurrencyPicker(recents, "Convert from", vm.settings.collectAsState().value.from) { vm.pick(it, true) }
            Sheet.ToPicker -> CurrencyPicker(recents, "Convert to", vm.settings.collectAsState().value.to) { vm.pick(it, false) }
            Sheet.AddFrom -> CurrencyPicker(recents, "Watch a pair \u00B7 1 of 2", null) { vm.pickForWatch(it) }
            Sheet.AddTo -> CurrencyPicker(recents, "Watch a pair \u00B7 2 of 2", null) { vm.pickForWatch(it) }
            Sheet.Alerts -> Alerts(vm, requestNotifications)
            Sheet.Settings -> SettingsSheet(vm, onAlerts = { vm.open(Sheet.Alerts) })
            Sheet.SettingsUpdate -> SettingsSheet(vm, onAlerts = { vm.open(Sheet.Alerts) }, updateFirst = true)
            Sheet.Multi -> MultiSheet(vm)
            Sheet.MultiAdd -> CurrencyPicker(recents, "Add to the list", null) { vm.addMulti(it) }
            Sheet.Export -> ExportSheet(vm)
            Sheet.None -> {}
        }
    }
}

@Composable
internal fun Title(text: String, modifier: Modifier = Modifier) {
    Text(text, color = Pal.current.text, fontSize = 24.sp, fontWeight = FontWeight.Light, modifier = modifier.padding(horizontal = 24.dp, vertical = 8.dp))
}

@Composable
fun CurrencyPicker(recentCodes: List<String>, title: String, selected: String?, onPick: (String) -> Unit) {
    val pal = Pal.current
    var query by remember { mutableStateOf("") }

    val q = query.trim()
    val list = remember(q) {
        if (q.isEmpty()) Currencies.all
        else Currencies.all.filter { it.code.contains(q, true) || it.name.contains(q, true) }
    }
    val recents = remember(recentCodes, q) {
        if (q.isEmpty()) recentCodes.mapNotNull { c -> Currencies.all.firstOrNull { it.code == c } }.take(4) else emptyList()
    }

    Column(Modifier.fillMaxHeight(0.92f)) {
        Title(title)
        Row(
            Modifier
                .padding(horizontal = 24.dp, vertical = 8.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(pal.key)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Search, null, tint = pal.subtext)
            Spacer(Modifier.width(12.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text("Search currency or code", color = pal.subtext, fontSize = 16.sp)
                BasicTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    textStyle = TextStyle(color = pal.text, fontSize = 16.sp),
                    cursorBrush = SolidColor(pal.accent),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) Icon(Icons.Outlined.Close, "Clear search", tint = pal.subtext, modifier = Modifier.size(20.dp).clickable { query = "" })
        }
        LazyColumn(Modifier.weight(1f).navigationBarsPadding()) {
            if (recents.isNotEmpty()) {
                item { Header("Recent") }
                items(recents, key = { "r" + it.code }) { CurrencyRow(it, it.code == selected) { onPick(it.code) } }
                item { Header("All currencies") }
            }
            items(list, key = { it.code }) { CurrencyRow(it, it.code == selected) { onPick(it.code) } }
        }
    }
}

@Composable
internal fun Header(text: String) {
    Text(text.uppercase(), color = Pal.current.subtext, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.padding(start = 24.dp, top = 16.dp, bottom = 4.dp))
}

@Composable
private fun CurrencyRow(c: Currency, selected: Boolean, onClick: () -> Unit) {
    val pal = Pal.current
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(c.flag, fontSize = 26.sp, modifier = Modifier.width(44.dp))
        Column(Modifier.weight(1f)) {
            Text(c.code, color = if (selected) pal.accent else pal.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(c.name, color = pal.subtext, fontSize = 13.sp)
        }
        if (selected) Box(Modifier.size(8.dp).clip(CircleShape).background(pal.accent))
    }
}

@Composable
private fun SettingsSheet(vm: ConverterViewModel, onAlerts: () -> Unit, updateFirst: Boolean = false) {
    val pal = Pal.current
    val s by vm.settings.collectAsState()
    val sources by vm.sources.collectAsState()
    val refreshing by vm.refreshing.collectAsState()
    val pair by vm.pair.collectAsState()

    Column(Modifier.fillMaxHeight(0.92f).navigationBarsPadding()) {
        Title(if (updateFirst) "Update available" else "Settings")
        // Arriving from the "update available" banner, the update comes first so the next step is the first thing seen.
        val updates: LazyListScope.() -> Unit = {
            item { Header("Updates") }
            item { UpdateRow(vm, highlight = updateFirst) }
            item { ToggleRow("Update automatically", "Check every few hours and install new versions in the background. Android may ask you to confirm the first one.", s.autoUpdate, vm::setAutoUpdate) }
        }
        LazyColumn(Modifier.weight(1f)) {
            if (updateFirst) updates()
            item { Header("Theme") }
            item {
                Row(Modifier.padding(horizontal = 24.dp, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(pal.key).padding(4.dp)) {
                    ThemeMode.entries.forEach { m ->
                        val sel = m == s.theme
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(11.dp)).background(if (sel) pal.accent else Color.Transparent)
                                .clickable { vm.setTheme(m) }.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) { Text(m.label, color = if (sel) pal.onAccent else pal.keyText, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
            if (Build.VERSION.SDK_INT >= 31) item { ToggleRow("Material You colours", "Take the accent from your wallpaper", s.dynamicColor, vm::setDynamic) }
            item { ToggleRow("Haptics", "Key presses and chart scrubbing", s.haptics, vm::setHaptics) }

            item { Header("Chart") }
            item { ToggleRow("Value labels", "Gridlines at round values, labelled on the left", s.chartValues, vm::setChartValues) }
            item { ToggleRow("Date labels", "Days, weeks, months or years along the bottom", s.chartDates, vm::setChartDates) }
            item { ToggleRow("Starting value line", "A dashed line where the range began, to read the change against", s.chartBaseline, vm::setChartBaseline) }

            item { Header("Decimals") }
            item { DecimalsRow("Rates", "Markets, the converter's rate line and the chart", s.rateDecimals, vm::setRateDecimals) }
            item { DecimalsRow("Converted amounts", "The converter's result", s.amountDecimals, vm::setAmountDecimals) }
            item { DecimalsRow("Unit prices", "The Unit price tab", s.unitDecimals, vm::setUnitDecimals) }
            item {
                Text(
                    "Auto adapts to each number. A fixed setting steps down if a number can't fit. Widgets have their own setting.",
                    color = pal.subtext, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                )
            }

            item { Header("Rate alerts") }
            item { NavRow("Manage alerts", "Get notified when a rate crosses a target", onAlerts) }

            if (!updateFirst) updates()

            item { Header("Data sources") }
            items(sources, key = { it.name }) { src ->
                val perSource = pair?.perSource?.get(src.name)
                Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(if (src.ok) pal.positive else if (src.updatedAt != null) pal.warning else pal.negative))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(src.name, color = pal.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(
                            buildString {
                                append(if (src.ok) "OK" else "Failed")
                                src.latencyMs?.let { append(" · ${it} ms") }
                                // The age of the numbers, not of the download: a daily feed fetched a minute ago can hold yesterday's rates.
                                (src.dataAt ?: src.updatedAt)?.let { append(" · data ${ago(it)}") }
                                val newest = pair?.updatedAt
                                if (perSource == null && newest != null && src.dataAt != null) {
                                    val lag = newest - src.dataAt
                                    if (lag > app.robfx.data.Consensus.LAG_MS) {
                                        append(" · behind, not used")
                                    } else if (lag > app.robfx.data.Consensus.LIVE_MS) {
                                        append(" · not used while live sources are current")
                                    }
                                }
                            },
                            color = pal.subtext, fontSize = 13.sp,
                        )
                    }
                    if (perSource != null) Text(Format.rate(perSource), color = pal.subtext, fontSize = 15.sp)
                }
            }
            item {
                Text(
                    "Coinbase and Wise follow the market through the day, and set the rate between them when both are current. Otherwise it is the " +
                        "median of every source, leaving out any more than 18 hours behind the freshest. " +
                        "The status pill turns amber if the rest disagree by more than 0.5%, or if even the newest rates are over 6 hours old while markets are open.",
                    color = pal.subtext, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                )
                Box(
                    Modifier.padding(horizontal = 24.dp, vertical = 12.dp).clip(RoundedCornerShape(50)).background(pal.key)
                        .clickable(enabled = !refreshing) { vm.refresh() }.padding(horizontal = 20.dp, vertical = 12.dp),
                ) { Text(if (refreshing) "Refreshing…" else "Refresh now", color = pal.accent, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
            }
            item {
                val ctx = androidx.compose.ui.platform.LocalContext.current
                Header("Diagnostics")
                NavRow("Copy diagnostic report", "If the app froze or crashed, copy this and send it with your report") {
                    val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("robFX diagnostics", app.robfx.diag.Diagnostics.report(ctx)))
                    android.widget.Toast.makeText(ctx, "Report copied", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
            item {
                Text("robFX ${vm.currentVersion} · Informational rates, not for trading.", color = pal.subtext, fontSize = 12.sp, modifier = Modifier.padding(24.dp))
            }
        }
    }
}

@Composable
private fun UpdateRow(vm: ConverterViewModel, highlight: Boolean = false) {
    val pal = Pal.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val state by vm.updateState.collectAsState()

    val (status, label, enabled, action) = when (val u = state) {
        UpdateState.Idle -> Quad("Not checked yet", "Check for updates", true) { vm.checkForUpdate() }
        UpdateState.Checking -> Quad("Checking\u2026", "Checking\u2026", false) {}
        UpdateState.UpToDate -> Quad("You're on the latest version", "Check again", true) { vm.checkForUpdate() }
        is UpdateState.Available -> Quad("Version ${u.info.version} is available", "Update to ${u.info.version}", true) { vm.installUpdate(u.info) }
        is UpdateState.NeedsPermission -> Quad("Allow robFX to install updates, then come back", "Allow installs", true) {
            ctx.startActivity(
                android.content.Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, android.net.Uri.parse("package:${ctx.packageName}"))
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
        is UpdateState.Downloading -> Quad("Downloading ${(u.progress * 100).toInt()}%", "Downloading\u2026", false) {}
        is UpdateState.Installing -> Quad("Installing ${u.info.version}\u2026", "Installing\u2026", false) {}
        is UpdateState.Failed -> Quad(u.message, if (u.info != null) "Try again" else "Check again", true) {
            u.info?.let { vm.installUpdate(it) } ?: vm.checkForUpdate()
        }
    }

    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)) {
        Text("robFX ${vm.currentVersion}", color = pal.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text(status, color = if (state is UpdateState.Failed) pal.negative else pal.subtext, fontSize = 13.sp)
        (state as? UpdateState.Available)?.info?.notes?.takeIf { it.isNotBlank() }?.let {
            Text(it.lines().take(6).joinToString("\n"), color = pal.subtext, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
        }
        (state as? UpdateState.Downloading)?.let {
            Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(pal.key)) {
                Box(Modifier.fillMaxWidth(it.progress.coerceIn(0f, 1f)).height(4.dp).background(pal.accent))
            }
        }
        // A short double pulse on the button when the user was sent here to press it.
        val pulse = remember { androidx.compose.animation.core.Animatable(1f) }
        androidx.compose.runtime.LaunchedEffect(highlight) {
            if (highlight) repeat(2) {
                pulse.animateTo(1.08f, androidx.compose.animation.core.tween(280))
                pulse.animateTo(1f, androidx.compose.animation.core.tween(280))
            }
        }
        val primary = state is UpdateState.Available || state is UpdateState.NeedsPermission || (state as? UpdateState.Failed)?.info != null
        Box(
            Modifier.padding(top = 12.dp).graphicsLayer { scaleX = pulse.value; scaleY = pulse.value }
                .clip(RoundedCornerShape(50)).background(if (primary) pal.accent else pal.key)
                .clickable(enabled = enabled, onClick = action).padding(horizontal = 20.dp, vertical = 12.dp),
        ) { Text(label, color = if (primary) pal.onAccent else if (enabled) pal.accent else pal.subtext, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
    }
}

private data class Quad(val status: String, val label: String, val enabled: Boolean, val action: () -> Unit)

/** One precision setting: a title and a scrollable row of Auto, 0 ... 6. */
@Composable
internal fun DecimalsRow(title: String, sub: String, value: Int, onChange: (Int) -> Unit) {
    val pal = Pal.current
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(title, color = pal.text, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 24.dp))
        Text(sub, color = pal.subtext, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 24.dp))
        Row(
            Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            (listOf(Format.AUTO) + (0..6)).forEach { d ->
                val sel = d == value
                val label = if (d == Format.AUTO) "Auto" else "$d"
                Box(
                    Modifier.semantics { contentDescription = "$title: " + if (d == Format.AUTO) "automatic" else "$d decimals" }
                        .clip(RoundedCornerShape(50)).background(if (sel) pal.accent else pal.key).clickable { onChange(d) }
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                ) { Text(label, color = if (sel) pal.onAccent else pal.keyText, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
internal fun ToggleRow(title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val pal = Pal.current
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 24.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = pal.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(sub, color = pal.subtext, fontSize = 13.sp)
        }
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = pal.accent, checkedThumbColor = pal.onAccent, uncheckedTrackColor = pal.key, uncheckedBorderColor = pal.subtext, uncheckedThumbColor = pal.subtext),
        )
    }
}

@Composable
private fun NavRow(title: String, sub: String, onClick: () -> Unit) {
    val pal = Pal.current
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 12.dp)) {
        Text(title, color = pal.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text(sub, color = pal.subtext, fontSize = 13.sp)
    }
}

@Composable
private fun Alerts(vm: ConverterViewModel, requestNotifications: () -> Unit) {
    val pal = Pal.current
    val s by vm.settings.collectAsState()
    val alerts by vm.alerts.collectAsState()
    val watched by vm.watchlist.collectAsState()
    vm.snapshot.collectAsState().value // recompose when rates arrive
    // Starts on the converter's pair; the Markets pairs are one tap away, so an alert doesn't need a detour through each.
    val current = app.robfx.data.WatchPair(s.from, s.to)
    var on by remember(s.from, s.to) { mutableStateOf(current) }
    val pair = vm.pairRate(on)

    val ctx = androidx.compose.ui.platform.LocalContext.current
    var muted by remember { mutableStateOf(!app.robfx.work.Notifier.canPost(ctx)) }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) { muted = !app.robfx.work.Notifier.canPost(ctx) }

    var above by remember { mutableStateOf(true) }
    var target by remember(on) { mutableStateOf(pair?.let { Format.rate(it.rate).replace(",", "") } ?: "") }
    // The field starts at today's rate, a target that would fire at once; it only counts once the user changes it.
    var edited by remember(on) { mutableStateOf(false) }
    val value = target.toDoubleOrNull()
    val now = pair?.rate
    // Opened before the first rates arrived: fill the field in when they do, unless something was typed meanwhile.
    androidx.compose.runtime.LaunchedEffect(on, now != null) {
        if (now != null && !edited && target.isEmpty()) target = Format.rate(now).replace(",", "")
    }
    // A target the rate has already passed would fire on the very next check: say so instead of accepting it.
    val met = value != null && now != null && app.robfx.data.AlertChecker.alreadyMet(above, value, now)
    var move by remember { mutableStateOf(false) }
    var pctText by remember { mutableStateOf("2") }
    var repeat by remember { mutableStateOf(false) }
    val pct = pctText.toDoubleOrNull()?.takeIf { it > 0 && it <= 50 }
    // Just added exactly this move alert: a second tap would only duplicate it.
    var moveAdded by remember(on, pctText, repeat) { mutableStateOf(false) }
    val ok = if (move) pct != null && now != null && !moveAdded else edited && value != null && value > 0 && !met

    Column(Modifier.fillMaxHeight(0.92f).navigationBarsPadding()) {
        Title("Rate alerts")
        LazyColumn(Modifier.weight(1f)) {
            item {
                Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(pal.key).padding(16.dp)) {
                    Text("New alert for ${on.key}", color = pal.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    val choices = (listOf(current) + watched).distinct()
                    if (choices.size > 1) Row(
                        Modifier.fillMaxWidth().padding(top = 10.dp).horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        choices.forEach { w ->
                            val sel = w == on
                            Box(
                                Modifier.clip(RoundedCornerShape(50)).background(if (sel) pal.accent else pal.bg)
                                    .selectable(selected = sel, role = androidx.compose.ui.semantics.Role.RadioButton) { on = w }
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                            ) { Text(w.key, color = if (sel) pal.onAccent else pal.keyText, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(pal.bg).padding(4.dp)) {
                        listOf(0 to "Rises to", 1 to "Falls to", 2 to "Moves \u00B1").forEach { (mode, label) ->
                            val sel = if (move) mode == 2 else mode == (if (above) 0 else 1)
                            Box(
                                Modifier.weight(1f).clip(RoundedCornerShape(9.dp)).background(if (sel) pal.accent else Color.Transparent)
                                    .clickable { move = mode == 2; if (mode != 2) above = mode == 0 }.padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) { Text(label, color = if (sel) pal.onAccent else pal.keyText, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (move) Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            BasicTextField(
                                value = pctText,
                                onValueChange = { raw -> pctText = raw.replace(',', '.').filter { c -> c.isDigit() || c == '.' }.take(5) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                textStyle = TextStyle(color = pal.accent, fontSize = 30.sp, fontWeight = FontWeight.Light),
                                cursorBrush = SolidColor(pal.accent),
                                // Only as wide as the number, so the % sits right after it.
                                modifier = Modifier.width(androidx.compose.foundation.layout.IntrinsicSize.Min).widthIn(min = 20.dp),
                            )
                            Text(" %", color = pal.accent, fontSize = 30.sp, fontWeight = FontWeight.Light)
                        } else BasicTextField(
                            value = target,
                            onValueChange = { raw ->
                                // Decimal keyboards in comma locales only offer ","; keep one separator, whichever was typed.
                                val t = raw.replace(',', '.').filter { c -> c.isDigit() || c == '.' }
                                val i = t.indexOf('.')
                                edited = true
                                target = if (i < 0) t else t.substring(0, i + 1) + t.substring(i + 1).replace(".", "")
                                // The direction follows the target: above today's rate means "rises to".
                                val v = target.toDoubleOrNull()
                                if (v != null && now != null && v != now) above = v > now
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            textStyle = TextStyle(color = pal.accent, fontSize = 30.sp, fontWeight = FontWeight.Light),
                            cursorBrush = SolidColor(pal.accent),
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            Modifier.clip(RoundedCornerShape(50)).background(if (ok) pal.accent else pal.bg)
                                .clickable(enabled = ok) {
                                    requestNotifications()
                                    if (move) { vm.addMoveAlert(pct!!, repeat, on); moveAdded = true } else vm.addAlert(above, value!!, repeat, on)
                                    // Back to untouched, so a second tap can't add the same alert twice.
                                    edited = false
                                }.padding(horizontal = 20.dp, vertical = 12.dp),
                        ) { Text("Add", color = if (ok) pal.onAccent else pal.subtext, fontWeight = FontWeight.Bold) }
                    }
                    if (pair == null) Text("Waiting for rates\u2026", color = pal.subtext, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                    pair?.let {
                        val hint = when {
                            move && moveAdded -> "Added. It's in the list below."
                            move -> pct?.let { p -> "When it moves ${Format.rate(p)}% either way from today's ${Format.rate(it.rate)}" } ?: "Enter a move between 0 and 50%"
                            !met -> "Now ${Format.rate(it.rate)}"
                            !edited -> "Now ${Format.rate(it.rate)}. Enter the rate you want to hear about."
                            above -> "Now ${Format.rate(it.rate)}, already at or above that. Pick a higher target."
                            else -> "Now ${Format.rate(it.rate)}, already at or below that. Pick a lower target."
                        }
                        Text(hint, color = if (!move && met && edited) pal.warning else pal.subtext, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp).clickable { repeat = !repeat }, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Keep watching", color = pal.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(
                                if (move) "After it fires, watch for the next move from there" else "After it fires, alert again once the rate has come back and crosses again",
                                color = pal.subtext, fontSize = 12.sp,
                            )
                        }
                        Switch(
                            checked = repeat, onCheckedChange = { repeat = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = pal.accent, checkedThumbColor = pal.onAccent, uncheckedTrackColor = pal.bg, uncheckedBorderColor = pal.subtext, uncheckedThumbColor = pal.subtext),
                        )
                    }
                }
            }
            if (muted && alerts.isNotEmpty()) item {
                Row(
                    Modifier.padding(horizontal = 24.dp, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(pal.key)
                        .clickable { openNotificationSettings(ctx) }.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Notifications are off for robFX, so alerts can't reach you.", color = pal.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Text("Turn on", color = pal.accent, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(start = 12.dp))
                }
            }
            if (alerts.isEmpty()) {
                item { Text("No alerts yet. Checked about every 30 minutes in the background.", color = pal.subtext, fontSize = 14.sp, modifier = Modifier.padding(24.dp)) }
            } else {
                item { Header("Your alerts") }
                items(alerts, key = { it.id }) { a -> AlertRow(a, vm.rate(a.from, a.to), onToggle = { vm.setAlertActive(a.id, it) }, onDelete = { vm.deleteAlert(a.id) }) }
            }
        }
    }
}

private fun openNotificationSettings(ctx: android.content.Context) {
    val i = if (Build.VERSION.SDK_INT >= 26) {
        android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName)
    } else {
        android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:${ctx.packageName}"))
    }
    runCatching { ctx.startActivity(i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** How close an armed alert is, e.g. "now 5.0716, 0.8% to go". Null when it isn't armed or there's no rate. */
internal fun alertProgress(a: Alert, now: Double?): String? {
    if (now == null || now <= 0 || !a.active || a.waiting) return null
    val base = a.base
    return if (a.isMove) base?.takeIf { it > 0 }?.let { "Now ${Format.rate(now)}, ${Format.percent(now / it - 1)} so far" }
    else "Now ${Format.rate(now)}, ${Format.percent(kotlin.math.abs(a.target / now - 1)).removePrefix("+")} to go"
}

@Composable
private fun AlertRow(a: Alert, now: Double?, onToggle: (Boolean) -> Unit, onDelete: () -> Unit) {
    val pal = Pal.current
    Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("${a.from}/${a.to}", color = if (a.active) pal.text else pal.subtext, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(
                (if (a.isMove) "Moves \u00B1${Format.rate(a.movePct ?: 0.0)}% from ${Format.rate(a.base ?: a.target)}" else (if (a.above) "Rises to " else "Falls to ") + Format.rate(a.target)) +
                    (if (a.repeat) " \u00B7 repeats" else "") + when {
                    a.active && a.waiting -> " \u00B7 hit ${a.triggeredRate?.let { Format.rate(it) } ?: ""}, waiting for it to come back".replace("  ", " ")
                    a.active && a.triggeredAt != null -> " \u00B7 last hit ${timeOf(a.triggeredAt)}"
                    a.active -> ""
                    a.triggeredAt != null -> " · hit ${a.triggeredRate?.let { Format.rate(it) } ?: ""} on ${timeOf(a.triggeredAt)}".replace("  ", " ")
                    else -> " · paused"
                },
                color = pal.subtext, fontSize = 13.sp,
            )
            alertProgress(a, now)?.let { Text(it, color = pal.subtext, fontSize = 13.sp) }
        }
        Switch(
            checked = a.active, onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(checkedTrackColor = pal.accent, checkedThumbColor = pal.onAccent, uncheckedTrackColor = pal.key, uncheckedBorderColor = pal.subtext, uncheckedThumbColor = pal.subtext),
        )
        Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onDelete), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Delete, "Delete alert", tint = pal.subtext)
        }
    }
}
