package app.expenseslog.ui.l2

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.expenseslog.ui.Catalog
import app.expenseslog.ui.canvas.T
import app.expenseslog.ui.kit.catColor
import app.expenseslog.ui.kit.catSoft
import app.expenseslog.ui.kit.iconVector

/*
 * The one skeleton shared by Add (6.2), Check this spend (5.5) and Transaction (7.3): a grey card that
 * leads with the category pill, then the amount with its pencil and the date pill; plain rows below
 * (Title, Paid with, Note), then Always use this, the original SMS, and two buttons at the bottom.
 */

/** Pushed-screen header: × or back, then the title at 22/600 with an optional summary under it. */
@Composable
fun L2Header(title: String, sub: String?, close: Boolean, onBack: () -> Unit, right: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        L2RoundButton(if (close) L2I.close else L2I.back, if (close) "Close" else "Back", onClick = onBack)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            T(title, 22, 600, L2.ink, ls = -0.02f, lh = 1.15f, maxLines = 1)
            if (sub != null) T(sub, 13, 400, L2.t3, maxLines = 1)
        }
        right?.invoke()
    }
}

/** The grey (or tinted) hero card. */
@Composable
fun TxHero(tint: Color = L2.grey, content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(tint).padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp), content = content)

/** Category pill: dashed "Pick a category" while empty, else the category's icon and "Food › Ordering in". */
@Composable
fun CatPill(cat: String?, sub: String?, placeholder: String = "Pick a category", onClick: () -> Unit) {
    if (cat == null) {
        Row(Modifier.height(40.dp).clip(CircleShape).clickable(onClick = onClick).dashedPill().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(L2I.grid, null, tint = L2.ink, modifier = Modifier.size(16.dp)); T(placeholder, 15, 600, L2.ink)
        }
    } else {
        Row(Modifier.height(40.dp).clip(CircleShape).background(Color.White).clickable(onClick = onClick).padding(start = 6.dp, end = 12.dp)
            .semantics { contentDescription = Catalog.label(cat, sub) + ". Change category" },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(28.dp).clip(RoundedCornerShape(9.dp)).background(catSoft(cat)), contentAlignment = Alignment.Center) { Icon(iconVector(Catalog.icon(cat)), null, tint = app.expenseslog.ui.kit.catInk(cat), modifier = Modifier.size(15.dp)) }
            T(Catalog.categoryName(cat) + (Catalog.subName(sub)?.let { " › $it" } ?: ""), 15, 600, L2.ink, maxLines = 1)
            Icon(L2I.chevDown, null, tint = L2.t2, modifier = Modifier.size(15.dp))
        }
    }
}

private fun Modifier.dashedPill(): Modifier = this.drawBehind {
    drawRoundRect(Color(0xFF8E95A2), cornerRadius = CornerRadius(size.height / 2), style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))))
}

/** Edit amount B (21 Dec): "₹ 350" at 52 with a 32 dp white pencil circle right next to the number; the whole
 *  number and pencil is one tap target (padding 6/10, radius 20) that opens [AmountSheet]. */
@Composable
fun TxAmount(rupees: String, color: Color = L2.ink, onEdit: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.offset(x = (-10).dp).clip(RoundedCornerShape(20.dp))
            .then(if (onEdit != null) Modifier.clickable(onClick = onEdit).semantics { contentDescription = "Change the amount, ₹$rupees" } else Modifier)
            .padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.weight(1f, fill = false), verticalAlignment = Alignment.Top) {
                T("₹", 26, 500, L2.t2, modifier = Modifier.padding(top = 7.dp, end = 4.dp))
                T(rupees, 52, 600, color, ls = -0.04f, num = true, lh = 1.02f, maxLines = 1)
            }
            if (onEdit != null) Box(Modifier.size(32.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                Icon(app.expenseslog.ui.kit.L.Pencil, null, tint = L2.t2, modifier = Modifier.size(15.dp))
            }
        }
    }
}

/**
 * Edit amount B: the "Change amount" sheet on the system decimal keyboard (no in-app keypad). A grey card with
 * ₹ and the amount at 52, selected at first, an orange caret and an inset ring while the keyboard is up.
 * "SMS said ₹X · Use this" under it. Save ₹X / Keep ₹X when unchanged / grey "Type an amount" when empty.
 * The keyboard's Done only hides the keyboard.
 */
@Composable
fun AmountSheet(title: String, sub: String, current: Long, sms: Long?, onSave: (Long) -> Unit, onClose: () -> Unit) {
    fun text(p: Long) = (p / 100).toString() + if (p % 100 != 0L) ".%02d".format(p % 100) else ""
    var tv by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(text(current), androidx.compose.ui.text.TextRange(0, text(current).length))) }
    val fr = androidx.compose.runtime.remember { androidx.compose.ui.focus.FocusRequester() }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    androidx.compose.runtime.LaunchedEffect(Unit) { kotlinx.coroutines.delay(150); fr.requestFocus(); keyboard?.show() }
    val typed = app.expenseslog.ui.Money.parse(tv.text)?.takeIf { it > 0 }
    val ime = imeVisible()
    app.expenseslog.ui.kit.KSheet(onClose) {
        Column(Modifier.fillMaxWidth().imePadding(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    T("Change amount", 22, 600, L2.ink, ls = -0.02f)
                    T(sub, 13, 400, L2.t3, maxLines = 1)
                }
                Box(Modifier.size(44.dp).clip(CircleShape).background(L2.grey).clickable(onClick = onClose).semantics { contentDescription = "Close" }, contentAlignment = Alignment.Center) {
                    Icon(app.expenseslog.ui.kit.L.Close, null, tint = L2.ink, modifier = Modifier.size(18.dp))
                }
            }
            val shape = RoundedCornerShape(28.dp)
            Column(Modifier.fillMaxWidth().clip(shape).background(L2.grey)
                .then(if (ime) Modifier.border(2.dp, Color(0x2414171C), shape) else Modifier)
                .clickable(indication = null, interactionSource = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) { fr.requestFocus(); keyboard?.show() }
                .padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    T("₹", 26, 500, L2.t2, modifier = Modifier.padding(top = 7.dp, end = 4.dp))
                    androidx.compose.foundation.text.BasicTextField(tv, { v -> val cl = v.text.filter { it.isDigit() || it == '.' }.let { t -> val i = t.indexOf('.'); if (i < 0) t.take(8) else t.substring(0, i).take(8) + "." + t.substring(i + 1).replace(".", "").take(2) }
                            tv = v.copy(text = cl, selection = if (cl == v.text) v.selection else androidx.compose.ui.text.TextRange(cl.length)) },
                        Modifier.weight(1f).focusRequester(fr), singleLine = true,
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(L2.orange),
                        textStyle = androidx.compose.ui.text.TextStyle(fontFamily = app.expenseslog.ui.theme.Geist, fontSize = androidx.compose.ui.unit.TextUnit(52f, androidx.compose.ui.unit.TextUnitType.Sp), lineHeight = androidx.compose.ui.unit.TextUnit(53f, androidx.compose.ui.unit.TextUnitType.Sp),
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, letterSpacing = androidx.compose.ui.unit.TextUnit(-0.04f, androidx.compose.ui.unit.TextUnitType.Em), color = L2.ink),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal, imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { keyboard?.hide() }))
                }
                if (sms != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    T("SMS said " + app.expenseslog.ui.Money.format(sms), 13, 400, L2.t2)
                    if (typed != sms) {
                        T("·", 13, 400, L2.t3)
                        T("Use this", 13, 600, L2.ink, modifier = Modifier.clip(CircleShape).clickable { val s0 = text(sms); tv = androidx.compose.ui.text.input.TextFieldValue(s0, androidx.compose.ui.text.TextRange(s0.length)) }.padding(horizontal = 4.dp, vertical = 2.dp))
                    }
                }
            }
            val label = when { typed == null -> "Type an amount"; typed == current -> "Keep " + app.expenseslog.ui.Money.format(typed); else -> "Save " + app.expenseslog.ui.Money.format(typed) }
            Box(Modifier.fillMaxWidth().height(56.dp).clip(CircleShape).background(if (typed != null) L2.ink else L2.grey)
                .clickable(enabled = typed != null) { if (typed != null) { keyboard?.hide(); onSave(typed) } }, contentAlignment = Alignment.Center) {
                T(label, 16, 600, if (typed != null) Color.White else Color(0xFFA3A9B4))
            }
        }
    }
}

/** White date pill: calendar, "Today, 29 Oct · 8:55 AM", chevron. */
@Composable
fun DatePill(text: String, bg: Color = Color.White, onClick: () -> Unit) =
    Row(Modifier.height(36.dp).clip(CircleShape).background(bg).clickable(onClick = onClick).padding(start = 12.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(L2I.cal, null, tint = L2.ink, modifier = Modifier.size(14.dp)); T(text, 14, 600, L2.ink, maxLines = 1); Icon(L2I.chevDown, null, tint = L2.t2, modifier = Modifier.size(14.dp))
    }

/** A plain detail row: grey icon square, small label, value (or a grey placeholder), optional sub line. */
@Composable
fun FieldRow(icon: ImageVector, label: String, value: String?, placeholder: String, sub: String? = null, top: Boolean = true, extra: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    if (top) Box(Modifier.fillMaxWidth().height(1.dp).background(L2.line))
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(L2.iconBg), contentAlignment = Alignment.Center) { Icon(icon, null, tint = L2.ink, modifier = Modifier.size(19.dp)) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            T(label, 13, 400, L2.t3)
            if (value.isNullOrBlank()) T(placeholder, 16, 400, L2.t2, maxLines = 2) else T(value, 16, 500, L2.ink, maxLines = 2)
            if (sub != null) T(sub, 13, 400, L2.t3, maxLines = 1)
            extra?.invoke()
        }
        Icon(L2I.chev, null, tint = L2.t4, modifier = Modifier.align(Alignment.CenterVertically).size(16.dp))
    }
}

/** L2 switch: 50x30. A9: the knob slides 150 ms while the track fills ink. */
@Composable
fun L2Switch(on: Boolean, onChange: (Boolean) -> Unit) {
    val p by androidx.compose.animation.core.animateFloatAsState(if (on) 1f else 0f, androidx.compose.animation.core.tween(150, easing = androidx.compose.animation.core.FastOutSlowInEasing), label = "sw")
    val track = androidx.compose.ui.graphics.lerp(Color(0xFFD5D9DF), L2.ink, p)
    Box(Modifier.size(50.dp, 30.dp).clip(CircleShape).background(track).clickable { onChange(!on) }.semantics { contentDescription = if (on) "On" else "Off" }.padding(3.dp), contentAlignment = Alignment.CenterStart) {
        Box(Modifier.offset(x = 20.dp * p).size(24.dp).shadow(1.dp, CircleShape).clip(CircleShape).background(Color.White))
    }
}

/** F3: the bank SMS stays behind "View SMS" until asked for; it opens and closes in 250 ms. */
@Composable
fun SmsRow(from: String, body: @Composable () -> Unit) {
    var open by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { open = !open }.semantics { contentDescription = if (open) "Hide the SMS" else "View SMS from $from" }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            if (open) T("Original SMS · $from", 13, 600, L2.t2, maxLines = 1, modifier = Modifier.weight(1f))
            else {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(L2.grey), contentAlignment = Alignment.Center) { Icon(L2I.msg, null, tint = L2.ink, modifier = Modifier.size(19.dp)) }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) { T("Read from", 13, 400, L2.t3); T("$from SMS", 15, 600, L2.ink, maxLines = 1) }
            }
            T(if (open) "Hide" else "View SMS", 14, 600, L2.ink)
            Icon(L2I.chevDown, null, tint = L2.ink, modifier = Modifier.size(15.dp).then(if (open) Modifier.graphicsLayer { rotationZ = 180f } else Modifier))
        }
        val spec = androidx.compose.animation.core.tween<androidx.compose.ui.unit.IntSize>(250, easing = androidx.compose.animation.core.FastOutSlowInEasing)
        androidx.compose.animation.AnimatedVisibility(open, enter = androidx.compose.animation.expandVertically(spec), exit = androidx.compose.animation.shrinkVertically(spec)) {
            Column(Modifier.padding(top = 6.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(L2.grey).padding(horizontal = 16.dp, vertical = 14.dp)) { body() }
        }
    }
}

/** Hint line and the bottom buttons: one ink button, or grey + ink side by side. */
@Composable
fun TxFooter(hint: String?, secondary: String?, primary: String, enabled: Boolean, onSecondary: () -> Unit = {}, hintLink: String? = null, onHintLink: () -> Unit = {}, onPrimary: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(Color.White)) {
    Box(Modifier.fillMaxWidth().height(1.dp).background(L2.line))
    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 22.dp, end = 22.dp, top = 10.dp, bottom = 22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (hint != null) androidx.compose.material3.Text(androidx.compose.ui.text.buildAnnotatedString {
            append(hint)
            if (hintLink != null) { append(" "); pushStyle(androidx.compose.ui.text.SpanStyle(color = L2.ink, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline)); append(hintLink); pop() }
        }, Modifier.fillMaxWidth().then(if (hintLink != null) Modifier.clickable(onClick = onHintLink) else Modifier), color = L2.t2, textAlign = TextAlign.Center,
            style = androidx.compose.ui.text.TextStyle(fontFamily = app.expenseslog.ui.theme.Geist, fontSize = androidx.compose.ui.unit.TextUnit(13f, androidx.compose.ui.unit.TextUnitType.Sp), lineHeight = androidx.compose.ui.unit.TextUnit(18.5f, androidx.compose.ui.unit.TextUnitType.Sp)))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (secondary != null) L2Button(secondary, L2Btn.GREY, modifier = Modifier.weight(1f), onClick = onSecondary)
            Box(Modifier.weight(1f).height(56.dp).clip(CircleShape).background(if (enabled) L2.ink else L2.grey).clickable(enabled = enabled, onClick = onPrimary), contentAlignment = Alignment.Center) {
                T(primary, 16, 600, if (enabled) Color.White else Color(0xFFA3A9B4))
            }
        }
    }
    }
}
