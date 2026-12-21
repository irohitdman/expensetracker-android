package app.expenseslog.ui.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.expenseslog.ui.Catalog
import app.expenseslog.ui.canvas.CanvasSized
import app.expenseslog.ui.canvas.T
import app.expenseslog.ui.kit.RadioDot
import app.expenseslog.ui.kit.catColor
import app.expenseslog.ui.kit.catSoft
import app.expenseslog.ui.kit.iconVector
import app.expenseslog.ui.l2.KharchaMark
import app.expenseslog.ui.l2.L2
import app.expenseslog.ui.l2.L2Btn
import app.expenseslog.ui.l2.L2Button
import app.expenseslog.ui.l2.L2I
import app.expenseslog.ui.l2.animationsOff

/*
 * Onboarding in the L2 structure (Rohit, 30 Nov): every step is a 56px grey icon tile, the title (30px),
 * one sentence, then ONE grey card (radius 28) whose rows are split by thin #E1E4E9 lines. A note sits at
 * the bottom of the content. A lone main button sits at the very bottom; a text button goes under it.
 */

private val Ease = CubicBezierEasing(.16f, 1f, .3f, 1f)

/** One onboarding step. [tile] replaces the icon tile's glyph (the Kharcha mark on Welcome). */
@Composable
fun OnbStep(
    icon: ImageVector?, title: String, sub: String,
    primary: Pair<String, () -> Unit>, secondary: Pair<String, () -> Unit>? = null,
    note: String? = null, primaryEnabled: Boolean = true, tile: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val progress = LocalOnbProgress.current
    val back = LocalOnbBack.current
    // B5: the header, step bar and buttons stay still between steps (a quick 150 ms cross-fade where their
    // text changes); only the middle content slides.
    val anim = LocalOnbAnim.current
    val still: Modifier = anim?.let { a -> with(a.scope) { Modifier.animateEnterExit(enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(150)), exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(150))) } } ?: Modifier
    val spec = androidx.compose.animation.core.tween<androidx.compose.ui.unit.IntOffset>(400, easing = androidx.compose.animation.core.FastOutSlowInEasing)
    val slide: Modifier = anim?.let { a -> with(a.scope) { Modifier.animateEnterExit(
        enter = androidx.compose.animation.slideInHorizontally(spec) { if (a.forward) it else -it * 3 / 10 },
        exit = androidx.compose.animation.slideOutHorizontally(spec) { if (a.forward) -it * 3 / 10 else it }) } } ?: Modifier
    CanvasSized { Column(Modifier.fillMaxSize().then(if (anim == null) Modifier.background(Color.White) else Modifier).statusBarsPadding().navigationBarsPadding()) {
        if (progress != null || back != null) {
            OnbBar(progress, back, still.fillMaxWidth().background(Color.White).padding(start = 22.dp, end = 22.dp, top = 14.dp))
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
            val minH = maxHeight
            Column(slide.fillMaxWidth().background(Color.White).verticalScroll(rememberScrollState()).heightIn(min = minH)
                .padding(start = 22.dp, end = 22.dp, top = if (progress != null || back != null) 26.dp else 58.dp, bottom = 8.dp)) {
                Box(Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background(L2.grey), contentAlignment = Alignment.Center) {
                    if (tile != null) tile() else if (icon != null) Icon(icon, null, tint = L2.ink, modifier = Modifier.size(26.dp))
                }
                VGap18()
                T(title, 30, 600, L2.ink, ls = -0.03f, lh = 1.12f)
                Spacer(Modifier.height(10.dp))
                T(sub, 15, 400, L2.t2, lh = 1.5f)
                Spacer(Modifier.height(24.dp))
                content()
                if (note != null) {
                    Spacer(Modifier.weight(1f))
                    T(note, 13, 400, L2.t3, align = TextAlign.Center, lh = 1.45f, modifier = Modifier.fillMaxWidth().padding(top = 18.dp))
                }
            }
        }
        Column(still.fillMaxWidth().background(Color.White).padding(start = 22.dp, end = 22.dp, top = 12.dp, bottom = 30.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            L2Button(primary.first, enabled = primaryEnabled, onClick = primary.second)
            if (secondary != null) L2Button(secondary.first, L2Btn.TEXT, 48, onClick = secondary.second)
        }
    } }
}

/** Back, the step bar and "7 of 8". */
@Composable
fun OnbBar(progress: Pair<Int, Int>?, back: (() -> Unit)?, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        if (back != null) app.expenseslog.ui.l2.L2RoundButton(L2I.back, "Back", L2.grey, onClick = back) else Spacer(Modifier.width(44.dp))
        if (progress != null) {
            Row(Modifier.weight(1f).semantics { contentDescription = "Step ${progress.first} of ${progress.second}" }, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                (1..progress.second).forEach { i -> Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(if (i <= progress.first) L2.ink else L2.line2)) }
            }
            T("${progress.first} of ${progress.second}", 13, 400, L2.t3, align = TextAlign.End, modifier = Modifier.width(44.dp))
        } else Spacer(Modifier.weight(1f))
    }
}

@Composable private fun VGap18() = Spacer(Modifier.height(18.dp))

/** The one grey card of a step. */
@Composable
fun OnbCard(modifier: Modifier = Modifier, padding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 2.dp), content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(L2.grey).padding(padding), content = content)

@Composable
private fun Divided(top: Boolean, content: @Composable () -> Unit) {
    if (top) Box(Modifier.fillMaxWidth().height(1.dp).background(L2.line2))
    content()
}

/** A fact: white icon square, title, one line. */
@Composable
fun FactRow(icon: ImageVector, title: String, sub: String, top: Boolean = true) = Divided(top) {
    Row(Modifier.fillMaxWidth().padding(vertical = 13.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        WhiteSquare(icon)
        Column(Modifier.padding(top = 1.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            T(title, 15, 600, L2.ink); T(sub, 13, 400, L2.t2, lh = 1.45f)
        }
    }
}

@Composable
private fun WhiteSquare(icon: ImageVector) = Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Color.White), contentAlignment = Alignment.Center) {
    Icon(icon, null, tint = L2.ink, modifier = Modifier.size(19.dp))
}

/** A choice as a radio row; tapping anywhere on the row picks it. */
@Composable
fun ChoiceRow(title: String, sub: String, on: Boolean, top: Boolean, tag: (@Composable () -> Unit)? = null, extra: (@Composable () -> Unit)? = null, onClick: () -> Unit) = Divided(top) {
    // E1: the ring sits on the left again.
    Row(Modifier.fillMaxWidth().clickable(role = Role.RadioButton, onClick = onClick).padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.padding(top = if (tag != null) 34.dp else 1.dp)) { RadioDot(on) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (tag != null) { tag(); Spacer(Modifier.height(4.dp)) }
            T(title, 16, 600, L2.ink); T(sub, 13, 400, L2.t2, lh = 1.45f)
            if (extra != null) extra()
        }
    }
}

/** Pill chip; [dot] draws the small status dot. */
@Composable
fun L2Chip(text: String, bg: Color = Color.White, fg: Color = L2.ink, dot: Color? = null, height: Int = 28, weight: Int = 600) {
    Row(Modifier.height(height.dp).clip(CircleShape).background(bg).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        if (dot != null) Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
        T(text, 13, weight, fg, maxLines = 1)
    }
}

/** The daily reminder row: the whole row opens the time sheet, the time sits on a white pill with a chevron. */
@Composable
fun ReminderRow(minutes: Int, top: Boolean = true, onClick: () -> Unit) = Divided(top) {
    val label = app.expenseslog.ui.settings.timeLabel(minutes)
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).semantics { contentDescription = "Daily reminder at $label. Change the time" }.padding(vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        WhiteSquare(L2I.clock)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) { T("Daily reminder", 15, 600, L2.ink); T("Only when something waits", 13, 400, L2.t2, lh = 1.45f) }
        Row(Modifier.height(34.dp).clip(CircleShape).background(Color.White).padding(start = 12.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            T(label, 14, 600, L2.ink); Icon(L2I.chevDown, null, tint = L2.t2, modifier = Modifier.size(15.dp))
        }
    }
}

/** Icon square in a category's colours. On a white card or tile ([onCard]) the square is white. */
@Composable
fun CatSquare(key: String, size: Int = 38, radius: Int = 12, icon: Int = 18, onCard: Boolean = false) =
    Box(Modifier.size(size.dp).clip(RoundedCornerShape(radius.dp)).background(if (onCard) Color.White else catSoft(key)), contentAlignment = Alignment.Center) {
        Icon(iconVector(Catalog.icon(key)), null, tint = app.expenseslog.ui.kit.catInk(key), modifier = Modifier.size(icon.dp))
    }

// ---------------------------------------------------------------- 2.1 Welcome

@Composable
fun WelcomeL2(onStart: () -> Unit, onRestore: () -> Unit) {
    val calm = animationsOff(LocalContext.current)
    val inA = remember { Animatable(if (calm) 1f else 0f) }
    LaunchedEffect(Unit) { inA.animateTo(1f, tween(500, easing = Ease)) }
    CompositionLocalProvider(LocalOnbProgress provides null, LocalOnbBack provides null) {
        OnbStep(null, "Know where your kharcha goes. Automatically.", "Kharcha reads your bank SMS and sorts every payment for you. No typing, no spreadsheets.",
            "Get started" to onStart, "Restore from Google Drive" to onRestore,
            note = "No account. Spends stay on your phone, backed up only to your own Drive if you choose.",
            tile = { KharchaMark(34.dp) }) {
            val s = L2.track
            Column(Modifier.graphicsLayer { alpha = inA.value; translationY = (1f - inA.value) * 10.dp.toPx() }.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(s.bg)
                .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp, 18.dp, 18.dp, 6.dp)).background(Color.White.copy(alpha = .8f)).padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    T("VM-HDFCBK · 8:14 PM", 12, 500, L2.t3)
                    T("Rs.250.00 debited from A/c XX1234 to ZOMATO on 31-10-26 via UPI. Ref 6301948823", 13, 400, L2.ink, lh = 1.45f)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(L2I.arrowDown, null, tint = s.t2, modifier = Modifier.size(15.dp)); T("Read and sorted for you", 13, 600, s.t2)
                }
                Column {
                    DemoTx("food", "Zomato", "Food › Ordering in", "₹250", false)
                    DemoTx("transport", "Uber Auto", "Transport › Cab & auto", "₹138", true)
                }
            }
        }
    }
}

@Composable
private fun DemoTx(key: String, name: String, sub: String, amt: String, top: Boolean) {
    if (top) Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0x293F5E4B)))
    Row(Modifier.fillMaxWidth().padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CatSquare(key, onCard = true)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) { T(name, 15, 500, L2.ink, maxLines = 1); T(sub, 13, 400, L2.track.t2) }
        T(amt, 15, 600, L2.ink)
    }
}

// ---------------------------------------------------------------- 2.2 Privacy

@Composable
fun PrivacyL2(onContinue: () -> Unit) = OnbStep(L2I.shield, "Your spends stay on your phone", "Kharcha is built so that no one else can see your spends. Not even us.",
    "Continue" to onContinue, note = "Delete everything any time from Settings.") {
    OnbCard {
        FactRow(L2I.noAccount, "No sign-up, no account", "We never ask for your name, email or phone number.", top = false)
        FactRow(L2I.server, "No Kharcha servers", "Your spends are never sent to us. There is nowhere for them to go.")
        FactRow(L2I.lock, "Locked on your phone", "Stored encrypted, behind your fingerprint or PIN.")
        FactRow(L2I.cloud, "Backup only if you choose", "Off unless you turn it on, and locked with a passphrase only you know.")
    }
}

// ---------------------------------------------------------------- 2.3 Choose how to track

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChooseL2(onPick: (manual: Boolean) -> Unit) {
    var manual by rememberSaveable { mutableStateOf(false) }
    OnbStep(L2I.sliders, "How should Kharcha track your spends?", "Either way, nothing goes to a server. You can switch any time in Settings.", "Continue" to { onPick(manual) }) {
        OnbCard {
            ChoiceRow("Automatically from bank SMS", "Kharcha reads only bank, card and UPI messages and sorts each spend for you. Your past 6 months fill in too.", !manual, top = false,
                tag = { L2Chip("Recommended", Color.White, L2.track.fg, L2.track.dot, 26) },
                extra = { FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("No typing", "OTPs never read", "Stays on your phone").forEach { L2Chip(it, Color.White, L2.t2, height = 26, weight = 500) } } }) { manual = false }
            ChoiceRow("I’ll add spends myself", "No SMS access at all. You add each spend with the + button, in about five seconds.", manual, top = true) { manual = true }
        }
    }
}

// ---------------------------------------------------------------- 2.4 SMS explainer

@Composable
fun ExplainerL2(onAllow: () -> Unit, onMyself: () -> Unit) = OnbStep(L2I.msg, "Let Kharcha read your bank SMS", "Each bank SMS becomes a sorted spend, right on your phone.",
    "Allow SMS access" to onAllow, "Add spends myself instead" to onMyself) {
    OnbCard {
        FactRow(L2I.msg, "Only money messages", "From banks, cards and UPI apps. Nothing personal.", top = false)
        FactRow(L2I.eyeOff, "OTPs are never read or kept", "We skip them completely.")
        FactRow(L2I.phone, "Nothing leaves your phone", "Turn it off any time in Settings.")
    }
    T("Android will ask to let Kharcha “send and view SMS messages”. That is Android’s name for SMS access. Kharcha never sends a message.", 13, 400, L2.t3, lh = 1.45f, modifier = Modifier.padding(top = 16.dp, start = 4.dp, end = 4.dp))
}

// ---------------------------------------------------------------- 2.6 Notifications

@Composable
fun NotificationsL2(onAllow: () -> Unit, onNotNow: () -> Unit) {
    val prefs = (LocalContext.current.applicationContext as app.expenseslog.ExpensesApp).prefs
    var mins by remember { mutableIntStateOf(prefs.reminderMinutes) }
    var pickTime by remember { mutableStateOf(false) }
    val calm = animationsOff(LocalContext.current)
    val drop = remember { Animatable(if (calm) 1f else 0f) }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(400); drop.animateTo(1f, tween(550, easing = Ease)) }
    OnbStep(L2I.bell, "Check each spend in one tap", "When a bank SMS comes in, Kharcha sends a notification. Approve it, or fix it, right from there.",
        "Allow notifications" to onAllow, "Not now, I’ll check in the app" to onNotNow) {
        OnbCard {
            Column(Modifier.padding(top = 16.dp, bottom = 15.dp).graphicsLayer { alpha = drop.value; translationY = (1f - drop.value) * -24.dp.toPx() }
                .shadow(12.dp, RoundedCornerShape(20.dp), ambientColor = Color(0x0F14171C), spotColor = Color(0x0F14171C))
                .fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White).padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { KharchaMark(18.dp); T("Kharcha · now", 12, 400, L2.t3) }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CatSquare("food", 36, 11, 17)
                    Column { T("₹250 at Zomato", 15, 600, L2.ink); T("Food › Ordering in", 13, 400, L2.t3) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { L2Chip("Approve", L2.ink, Color.White, height = 32); L2Chip("Not a spend", L2.grey, height = 32); L2Chip("Change", L2.grey, height = 32) }
            }
            FactRow(L2I.lock, "Amounts stay hidden on your lock screen", "Unlock to see them and act.")
            FactRow(L2I.swipe, "Swipe one away and it waits", "It waits for you behind the bell on Home.")
            ReminderRow(mins) { pickTime = true }
        }
    }
    if (pickTime) app.expenseslog.ui.settings.ReminderTimeSheet({ pickTime = false }) { mins = it; pickTime = false }
}

// ---------------------------------------------------------------- 2.7a A few spends need a look

/**
 * 2.7a (canvas Onb-Unsure, 21 Dec): only after the import, and only when some spends wait in To check.
 * Three small demos on one grey card: a card that nudges right (Approve), one that nudges left (Not a
 * spend), and one with no category that gets a tap. This replaces the To check walkthrough.
 */
@Composable
fun UnsureL2(count: Int, onDone: () -> Unit) {
    val calm = animationsOff(LocalContext.current)
    val inf = androidx.compose.animation.core.rememberInfiniteTransition(label = "unsure")
    fun spec(delay: Int) = androidx.compose.animation.core.infiniteRepeatable<Float>(androidx.compose.animation.core.keyframes {
        durationMillis = 2800; 0f at 0; 0f at 420 using CubicBezierEasing(.4f, 0f, .2f, 1f); 1f at 1120; 1f at 1960 using CubicBezierEasing(.4f, 0f, .2f, 1f); 0f at 2520 }, initialStartOffset = androidx.compose.animation.core.StartOffset(delay))
    val r by inf.animateFloat(0f, 1f, spec(600), label = "r")
    val l by inf.animateFloat(0f, 1f, spec(2000), label = "l")
    val tap by inf.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.keyframes { durationMillis = 2800; 0f at 0; 1f at 1400; 0f at 2800 }, initialStartOffset = androidx.compose.animation.core.StartOffset(1200)), label = "t")
    OnbStep(L2I.swap, if (count == 1) "1 spend needs a look" else "$count spends need a look",
        "When Kharcha isn’t sure about a spend, it waits in To check on Home. Each one takes a swipe.", "Got it" to onDone) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(L2.grey).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            DemoSwipe(if (calm) 1f else r, true, "food", "Zomato", "Food › Ordering in", "₹250")
            DemoLine("Swipe right to approve", "Its category is already right.")
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFE1E4E9)))
            DemoSwipe(if (calm) 1f else l, false, null, "To ICICI ••5678", "Your own account, from HDFC", "₹1,146")
            DemoLine("Swipe left if it isn’t a spend", "Like a transfer to your own account.")
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFE1E4E9)))
            Box(Modifier.fillMaxWidth().shadow(1.dp, RoundedCornerShape(16.dp), ambientColor = Color(0x1414171C), spotColor = Color(0x1414171C)).clip(RoundedCornerShape(16.dp)).background(Color.White).padding(horizontal = 12.dp, vertical = 10.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DemoRow(null, "Ramesh Kumar", "HDFC ••1234 · UPI", "₹40")
                    Box(Modifier.clip(CircleShape).dashed().padding(horizontal = 10.dp, vertical = 5.dp)) { T("What was this for?", 12, 400, L2.t2) }
                }
                if (!calm) Box(Modifier.align(Alignment.BottomStart).padding(start = 92.dp).offset(y = 1.dp).size(26.dp)
                    .graphicsLayer { val k = 1f - .2f * tap; scaleX = k; scaleY = k; alpha = 1f - .4f * tap }.clip(CircleShape).background(Color(0x2914171C)).border(6.dp, Color(0x0F14171C), CircleShape))
            }
            DemoLine("No category yet? Tap it", "Pick its category, and it’s filed.")
        }
    }
}

private fun Modifier.dashed(): Modifier = this.then(androidx.compose.ui.Modifier.drawBehind {
    drawRoundRect(Color(0xFFC7CCD4), cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2),
        style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))))
})

@Composable
private fun DemoLine(title: String, sub: String) = Column(verticalArrangement = Arrangement.spacedBy(2.dp)) { T(title, 15, 600, L2.ink); T(sub, 13, 400, L2.t2, lh = 1.4f) }

@Composable
private fun DemoRow(cat: String?, name: String, sub: String, amt: String) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(if (cat != null) catSoft(cat) else L2.grey), contentAlignment = Alignment.Center) {
        Icon(if (cat != null) iconVector(Catalog.icon(cat)) else L2I.swap, null, tint = if (cat != null) app.expenseslog.ui.kit.catInk(cat) else L2.t2, modifier = Modifier.size(16.dp))
    }
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) { T(name, 14, 500, L2.ink, maxLines = 1); T(sub, 12, 400, L2.t2, maxLines = 1) }
    T(amt, 14, 600, L2.ink)
}

/** A card on its green or red panel, slid [f] of the way (118 dp) to show what the swipe does. */
@Composable
private fun DemoSwipe(f: Float, right: Boolean, cat: String?, name: String, sub: String, amt: String) {
    Box(Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(16.dp)).background(if (right) Color(0xFF0E6A33) else Color(0xFFB42318))) {
        Row(Modifier.align(if (right) Alignment.CenterStart else Alignment.CenterEnd).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(if (right) L2I.check else L2I.close, null, tint = Color.White, modifier = Modifier.size(16.dp)); T(if (right) "Approve" else "Not a spend", 13, 600, Color.White)
        }
        Box(Modifier.fillMaxSize().offset(x = (118f * f * (if (right) 1 else -1)).dp).clip(RoundedCornerShape(16.dp)).background(Color.White).padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
            DemoRow(cat, name, sub, amt)
        }
    }
}

// ---------------------------------------------------------------- 2.7 Importing past SMS

@Composable
fun ImportL2(state: ImportState, onContinue: () -> Unit) {
    val calm = animationsOff(LocalContext.current)
    var started by remember { mutableStateOf(calm) }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(150); started = true }
    val n by animateIntAsState(if (started) state.found else 0, tween(if (calm) 0 else 1400, easing = Ease), label = "found")
    val fill by animateFloatAsState(if (started) state.fraction.coerceIn(.02f, 1f) else 0f, tween(if (calm) 0 else 1400, easing = Ease), label = "fill")
    OnbStep(L2I.down, "Reading the last 6 months", "This takes about a minute. You can start using the app now.",
        "Continue" to onContinue, note = "Read on your phone. Your SMS never leave it.") {
        OnbCard(padding = PaddingValues(18.dp)) {
            T("Transactions found", 15, 500, L2.t2)
            T("%,d".format(n), 48, 600, L2.ink, ls = -0.045f, num = true, lh = 1.1f)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f).height(8.dp).clip(CircleShape).background(Color(0x1414171C)).semantics { contentDescription = "${(state.fraction * 100).toInt()}% read" }) {
                    Box(Modifier.fillMaxWidth(fill).fillMaxHeight().clip(CircleShape).background(L2.ink))
                }
                T(if (state.done) "Done" else (state.upTo?.let { "Up to $it · " } ?: "") + "${(state.fraction * 100).toInt()}%", 13, 400, L2.t2, maxLines = 1)
            }
            if (state.accounts.isNotEmpty()) {
                Spacer(Modifier.height(12.dp)); Box(Modifier.fillMaxWidth().height(1.dp).background(L2.line2)); Spacer(Modifier.height(10.dp))
                T("Accounts found", 13, 600, L2.t2)
                state.accounts.take(4).forEachIndexed { i, (name, c) ->
                    if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(L2.line2))
                    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) { T(name, 14, 400, L2.ink, modifier = Modifier.weight(1f)); T("$c", 14, 600, L2.ink, num = true) }
                }
            }
            if (state.cats.isNotEmpty()) {
                Spacer(Modifier.height(4.dp)); Box(Modifier.fillMaxWidth().height(1.dp).background(L2.line2)); Spacer(Modifier.height(12.dp))
                T("Sorted so far", 13, 600, L2.t2)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.cats.take(4).forEach { (k, c) ->
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(Color.White).padding(horizontal = 4.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            CatSquare(k, 34, 11, 17); T(Catalog.categoryName(k), 12, 400, L2.t2, maxLines = 1); T("$c", 15, 600, L2.ink, num = true)
                        }
                    }
                    repeat(4 - state.cats.size.coerceAtMost(4)) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- 2.7b Your categories

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoriesL2(vm: app.expenseslog.ui.KharchaViewModel, onDone: () -> Unit) {
    val base = Catalog.expense(includeHidden = true).take(8)
    var off by remember { mutableStateOf(base.filter { it.hidden }.map { it.key }.toSet()) }
    class Extra(val name: String, val icon: String, val color: Long, val subs: List<String>)
    val options = listOf(Extra("Family", "phone", 0xFF527CF8, listOf("Parents", "Kids")), Extra("Gift", "gift", 0xFFDE6389, listOf("Birthdays", "Weddings")), Extra("Education", "receipt", 0xFF9F5AC7, listOf("Courses", "Books")), Extra("Travel", "plane", 0xFF09A48F, listOf("Flights", "Stays")), Extra("Pets", "pets", 0xFF885810, listOf("Food", "Vet", "Grooming")))
    val added = remember { mutableStateListOf<Extra>() }
    var creating by remember { mutableStateOf(false) }
    val n = base.size - off.size + added.size
    OnbStep(L2I.grid, "Your categories", "Tap one to hide it. Spends already sorted into a hidden one stay there and still count. Rename them later in Settings.",
        ("Use $n categor" + if (n == 1) "y" else "ies") to {
            base.forEach { c -> if ((c.key in off) != c.hidden) vm.setHidden(c.key, c.key in off) }
            added.forEach { vm.createCategory(it.name, it.icon, it.color, it.subs) }
            onDone()
        }, primaryEnabled = n > 0) {
        val tiles: List<@Composable (Modifier) -> Unit> = base.map { c -> @Composable { m: Modifier ->
            CatTile(m, c.name, c.key !in off, catSoft(c.key), catColor(c.key), iconVector(Catalog.icon(c.key))) { off = if (c.key in off) off - c.key else off + c.key } } } +
            added.map { e -> @Composable { m: Modifier -> val col = Color(app.expenseslog.data.CategoryColors.display(e.color))
                CatTile(m, e.name, true, app.expenseslog.data.CategoryColors.tint(e.color)?.let { Color(it) } ?: app.expenseslog.ui.kit.softOf(col), col, iconVector(e.icon)) { added.remove(e) } } }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            tiles.chunked(4).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { row.forEach { it(Modifier.weight(1f)) }; repeat(4 - row.size) { Spacer(Modifier.weight(1f)) } } }
        }
        Spacer(Modifier.height(12.dp))
        OnbCard(padding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)) {
            T("Add more", 14, 600, L2.t2)
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                options.filter { o -> added.none { it.name == o.name } }.forEach { o -> PlusChip(o.name) { added.add(o) } }
                PlusChip("New") { creating = true }
            }
        }
    }
    if (creating) app.expenseslog.ui.settings.NewCategorySheet(onClose = { creating = false }) { name, icon, color, subs -> added.add(Extra(name, icon, color, subs)); creating = false }
}

@Composable
private fun PlusChip(text: String, onClick: () -> Unit) =
    Row(Modifier.height(34.dp).clip(CircleShape).background(Color.White).clickable(onClick = onClick).padding(start = 10.dp, end = 13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(L2I.plus, null, tint = L2.ink, modifier = Modifier.size(15.dp)); T(text, 14, 500, L2.ink)
    }

@Composable
private fun CatTile(m: Modifier, name: String, on: Boolean, tint: Color, color: Color, icon: ImageVector, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Box(m.clip(shape).background(if (on) tint else Color.White).then(if (on) Modifier else Modifier.border(1.dp, L2.line2, shape))
        .clickable(role = Role.Checkbox, onClick = onClick).semantics { contentDescription = name + if (on) ", on" else ", hidden" }) {
        Column(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 14.dp, bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(if (on) Color.White else L2.grey), contentAlignment = Alignment.Center) { Icon(icon, null, tint = if (on) color else L2.t4, modifier = Modifier.size(20.dp)) }
            T(name, 13, 600, if (on) L2.ink else L2.t3, maxLines = 1)
        }
        if (on) Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(18.dp).clip(CircleShape).background(L2.ink), contentAlignment = Alignment.Center) { Icon(L2I.check, null, tint = Color.White, modifier = Modifier.size(11.dp)) }
    }
}

// ---------------------------------------------------------------- 2.8 App lock

@Composable
fun LockChoiceL2(fingerprintAvailable: Boolean, onTurnOn: (fingerprint: Boolean) -> Unit, onSkip: () -> Unit) {
    var fp by rememberSaveable { mutableStateOf(fingerprintAvailable) }
    OnbStep(L2I.lock, "Lock the app?", "Your spending is private. Ask for your fingerprint or a PIN each time the app opens.",
        "Turn on app lock" to { onTurnOn(fp) }, "Skip for now" to onSkip) {
        OnbCard {
            if (fingerprintAvailable) ChoiceRow("Fingerprint", "Falls back to your PIN", fp, top = false) { fp = true }
            ChoiceRow("PIN only", "A 4-digit code just for this app", !fp, top = fingerprintAvailable) { fp = false }
        }
    }
}

// ---------------------------------------------------------------- 3.1 / 3.2 Manual set-up, SMS refused

@Composable
fun ManualL2(denied: Boolean, onContinue: () -> Unit, onTryAgain: (() -> Unit)?) {
    val prefs = (LocalContext.current.applicationContext as app.expenseslog.ExpensesApp).prefs
    var mins by remember { mutableIntStateOf(prefs.reminderMinutes) }
    var pickTime by remember { mutableStateOf(false) }
    OnbStep(if (denied) L2I.msg else L2I.plus,
        if (denied) "No SMS access. Kharcha still works." else "You’ll add spends yourself",
        if (denied) "You’ll add spends yourself for now. Nothing else is missing." else "No SMS access. Everything else works the same: categories, Spending, budgets and backup.",
        "Continue" to onContinue, onTryAgain?.let { "Try SMS access again" to it }) {
        OnbCard {
            NavPillDemo()
            FactRow(L2I.plus, "Add with the orange + button", "Amount, category, done. Kharcha remembers your usual spends.")
            FactRow(L2I.msg, "Want it automatic later?", "Turn on SMS tracking in Settings. Your entries stay.")
            ReminderRow(mins) { pickTime = true }
        }
    }
    if (pickTime) app.expenseslog.ui.settings.ReminderTimeSheet({ pickTime = false }, sub = "A nudge to add the day’s spends. Pick when it suits you.") { mins = it; pickTime = false }
}

/** The real navigation pill with the breathing orange + (the one place orange appears on 3.1). */
@Composable
private fun NavPillDemo() {
    val calm = animationsOff(LocalContext.current)
    val t = if (calm) 0f else {
        val inf = androidx.compose.animation.core.rememberInfiniteTransition(label = "breathe")
        inf.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(tween<Float>(1200, easing = CubicBezierEasing(.4f, 0f, .2f, 1f)), androidx.compose.animation.core.RepeatMode.Reverse), label = "b").value
    }
    Box(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 15.dp), contentAlignment = Alignment.Center) {
        Row(Modifier.width(230.dp).height(58.dp).clip(CircleShape).background(L2.brandInk).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceAround) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(L2.cream), contentAlignment = Alignment.Center) { Icon(L2I.navHome, null, tint = L2.brandInk, modifier = Modifier.size(18.dp)) }
            Icon(L2I.navSpending, null, tint = Color(0xFF8E867F), modifier = Modifier.size(18.dp))
            Box(Modifier.graphicsLayer { scaleX = 1f + .06f * t; scaleY = 1f + .06f * t }.shadow((2 + 8 * t).dp, CircleShape, ambientColor = L2.orange, spotColor = L2.orange)
                .size(46.dp).clip(CircleShape).background(L2.orange), contentAlignment = Alignment.Center) { Icon(L2I.plus, null, tint = Color.White, modifier = Modifier.size(22.dp)) }
            Icon(L2I.navBudgets, null, tint = Color(0xFF8E867F), modifier = Modifier.size(18.dp))
            Icon(L2I.navSettings, null, tint = Color(0xFF8E867F), modifier = Modifier.size(18.dp))
        }
    }
}
