package app.expenseslog.ui.settings

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.expenseslog.data.CategoryColors
import app.expenseslog.data.CategoryEntity
import app.expenseslog.ui.Catalog
import app.expenseslog.ui.KharchaViewModel
import app.expenseslog.ui.canvas.CanvasSized
import app.expenseslog.ui.canvas.T
import app.expenseslog.ui.kit.IconChoices
import app.expenseslog.ui.kit.KSheet
import app.expenseslog.ui.kit.L
import app.expenseslog.ui.kit.catColor
import app.expenseslog.ui.kit.catSoft
import app.expenseslog.ui.kit.iconVector
import app.expenseslog.ui.l2.L2
import app.expenseslog.ui.l2.L2Btn
import app.expenseslog.ui.l2.L2Button
import app.expenseslog.ui.l2.L2Field
import app.expenseslog.ui.l2.L2Header
import app.expenseslog.ui.l2.L2I
import app.expenseslog.ui.l2.L2SheetHead
import app.expenseslog.ui.l2.ReorderColumn

/*
 * 10.3 Categories, 10.4 one category's subcategories and 10.5 New category, rebuilt to the L2 boards
 * (0.10.1). Drag and drop is the shared ReorderColumn (P3); text fields are L2Field (B10).
 */

private fun subsLine(key: String): String {
    val all = Catalog.subs(key, includeHidden = true); val hidden = all.count { it.hidden }
    return "${all.size} subcategor" + (if (all.size == 1) "y" else "ies") + if (hidden > 0) " · $hidden hidden" else ""
}

/** The grip: six dots in a 44 dp drag area. */
@Composable
private fun Grip(mod: Modifier) = Box(mod.size(width = 30.dp, height = 44.dp).semantics { contentDescription = "Drag to reorder" }, contentAlignment = Alignment.Center) {
    Icon(L.DragIndicator, null, tint = L2.t4, modifier = Modifier.size(18.dp))
}

@Composable
private fun ShowButton(onClick: () -> Unit) = Box(Modifier.height(40.dp).clip(CircleShape).background(L2.grey).clickable(onClick = onClick).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) { T("Show", 14, 600, L2.ink) }

@Composable
private fun Divider() = Box(Modifier.fillMaxWidth().height(1.dp).background(L2.line))

/** 10.3: every category with a grip; hidden ones in their own group with Show. */
@Composable
fun CategoriesScreen(vm: KharchaViewModel, onBack: () -> Unit, onOpen: (String) -> Unit) = CanvasSized {
    var creating by remember { mutableStateOf(false) }
    val cats = Catalog.expense(includeHidden = true)
    val shown = cats.filter { !it.hidden }
    val hidden = cats.filter { it.hidden } + Catalog.system(includeHidden = true).filter { it.key == "uncategorized" }
    val subCount = shown.sumOf { Catalog.subs(it.key).size }
    Column(Modifier.fillMaxSize().background(Color.White).verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(start = 22.dp, end = 22.dp, top = 12.dp, bottom = 40.dp)) {
        L2Header("Categories", "${shown.size} categories · $subCount subcategories", close = false, onBack = onBack) {
            Row(Modifier.height(44.dp).clip(CircleShape).background(L2.grey).clickable { creating = true }.padding(start = 12.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(L2I.plus, null, tint = L2.ink, modifier = Modifier.size(16.dp)); T("New", 15, 600, L2.ink)
            }
        }
        Spacer(Modifier.height(16.dp))
        T("Drag to reorder. Tap one to rename it or hide it: hidden ones stay on old spends but aren’t offered for new ones.", 14, 400, L2.t2, lh = 1.5f)
        Spacer(Modifier.height(12.dp))
        ReorderColumn(shown, { it.key }, onReorder = { vm.reorder(it) }) { c, lifted, grip, long ->
            CatRow(c, lifted, grip, long, onClick = { onOpen(c.key) })
        }
        if (hidden.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            T("Hidden", 13, 600, L2.t2)
            Spacer(Modifier.height(6.dp))
            hidden.forEach { c ->
                Row(Modifier.fillMaxWidth().clickable(enabled = c.key != "uncategorized") { onOpen(c.key) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.graphicsLayer { alpha = .5f }.size(40.dp).clip(RoundedCornerShape(12.dp)).background(if (c.key == "uncategorized") L2.grey else catSoft(c.key)), contentAlignment = Alignment.Center) {
                        Icon(iconVector(Catalog.icon(c.key)), null, tint = catColor(c.key), modifier = Modifier.size(18.dp))
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        T(c.name, 17, 600, L2.t3, maxLines = 1); T("Kept on old spends, not offered for new ones", 13, 400, L2.t4, lh = 1.35f)
                    }
                    ShowButton { vm.setHidden(c.key, false) }
                }
            }
        }
    }
    if (creating) NewCategorySheet(onClose = { creating = false }) { name, icon, color, subs -> vm.createCategory(name, icon, color, subs); creating = false }
}

@Composable
private fun CatRow(c: CategoryEntity, lifted: Boolean, grip: Modifier, long: Modifier, onClick: () -> Unit) {
    val bg by animateColorAsState(if (lifted) Color.White else Color.White, tween(100), label = "lift")
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(if (lifted) 16.dp else 0.dp)).background(bg).then(long).clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            Grip(grip)
            Spacer(Modifier.width(4.dp))
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(catSoft(c.key)), contentAlignment = Alignment.Center) { Icon(iconVector(Catalog.icon(c.key)), null, tint = catColor(c.key), modifier = Modifier.size(18.dp)) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) { T(c.name, 17, 600, L2.ink, maxLines = 1); T(subsLine(c.key), 13, 400, L2.t3, maxLines = 1) }
            Icon(L2I.chev, null, tint = L2.t4, modifier = Modifier.size(16.dp))
        }
        if (!lifted) Divider()
    }
}

/** 10.4: one category's subcategories, under the grey card with Rename. */
@Composable
fun CategoryEditScreen(vm: KharchaViewModel, key: String, onBack: () -> Unit) = CanvasSized {
    val cat = Catalog.get(key) ?: return@CanvasSized
    val subs = Catalog.subs(key, includeHidden = true)
    val shown = subs.filter { !it.hidden }; val hidden = subs.filter { it.hidden }
    var renaming by remember { mutableStateOf<CategoryEntity?>(null) }
    var adding by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(Color.White).verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(start = 22.dp, end = 22.dp, top = 12.dp, bottom = 40.dp)) {
        L2Header(cat.name, subsLine(key), close = false, onBack = onBack)
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(L2.grey).padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(Color.White), contentAlignment = Alignment.Center) { Icon(iconVector(cat.icon), null, tint = catColor(key), modifier = Modifier.size(24.dp)) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) { T(cat.name, 20, 600, L2.ink, maxLines = 1); T(subsLine(key), 13, 400, L2.t2) }
            Box(Modifier.height(40.dp).clip(CircleShape).background(Color.White).clickable { renaming = cat }.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) { T("Rename", 14, 600, L2.ink) }
        }
        Spacer(Modifier.height(8.dp))
        ReorderColumn(shown, { it.key }, onReorder = { vm.reorder(it) }) { s, lifted, grip, long ->
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(if (lifted) 16.dp else 0.dp)).background(Color.White).then(long).clickable { renaming = s }) {
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Grip(grip); Spacer(Modifier.width(4.dp))
                    T(s.name, 17, 500, L2.ink, maxLines = 1, modifier = Modifier.weight(1f))
                    Icon(L2I.chev, null, tint = L2.t4, modifier = Modifier.size(16.dp))
                }
                if (!lifted) Divider()
            }
        }
        hidden.forEach { s ->
            Row(Modifier.fillMaxWidth().clickable { renaming = s }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(width = 30.dp, height = 44.dp), contentAlignment = Alignment.Center) { Icon(L.DragIndicator, null, tint = L2.line2, modifier = Modifier.size(18.dp)) }
                Spacer(Modifier.width(4.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) { T(s.name, 17, 500, L2.t4, maxLines = 1); T("Hidden", 12, 400, L2.t4) }
                ShowButton { vm.setHidden(s.key, false) }
            }
            Divider()
        }
        Row(Modifier.fillMaxWidth().clickable { adding = true }.padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(30.dp).dashed(), contentAlignment = Alignment.Center) { Icon(L2I.plus, null, tint = L2.ink, modifier = Modifier.size(15.dp)) }
            T("New subcategory", 17, 600, L2.ink)
        }
    }
    renaming?.let { r ->
        val isCat = r.parentKey == null
        NameSheet(if (isCat) "Rename category" else r.name, if (isCat) null else "Under ${cat.name}. Renaming keeps every spend filed here.", r.name, "Save",
            hide = if (isCat) (if (r.hidden) "Show this category" else "Hide this category") else (if (r.hidden) "Show it again" else "Hide it"),
            onHide = { vm.setHidden(r.key, !r.hidden); renaming = null; if (isCat && !r.hidden) onBack() }, onClose = { renaming = null }) { name -> vm.renameCategory(r.key, name); renaming = null }
    }
    if (adding) NameSheet("New subcategory", "Under ${cat.name}.", "", "Add", hide = null, onHide = {}, onClose = { adding = false }) { name -> vm.addSubcategory(key, name); adding = false }
}

private fun Modifier.dashed() = this.drawBehind {
    drawRoundRect(Color(0xFF8E95A2), cornerRadius = CornerRadius(size.minDimension / 2), style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))))
}

/** Rename / add sheet: one L2 field, the main button names the action, an optional hide action under it. */
@Composable
private fun NameSheet(title: String, sub: String?, initial: String, action: String, hide: String?, onHide: () -> Unit, onClose: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(250); runCatching { focus.requestFocus() } }
    KSheet(onClose) { CanvasSized { Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        L2SheetHead(title, sub, onClose)
        L2Field(name, { name = it.take(30) }, "Name", fieldLabel = "Name", focusRequester = focus, onDone = { if (name.isNotBlank()) onSave(name.trim()) })
        L2Button(action, enabled = name.isNotBlank() && name.trim() != initial.trim() || (initial.isEmpty() && name.isNotBlank())) { onSave(name.trim()) }
        if (hide != null) L2Button(hide, L2Btn.TEXT, 48, onClick = onHide)
    } } }
}

/** 10.5 New category: name, icon, colour, at least one subcategory; the button names what it makes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewCategorySheet(onClose: () -> Unit, onCreate: (String, String, Long, List<String>) -> Unit) {
    var name by remember { mutableStateOf("") }
    var icon by remember { mutableStateOf(IconChoices.first()) }
    var color by remember { mutableStateOf(CategoryColors.palette[2]) }
    val subs = remember { mutableStateListOf<String>() }
    var subInput by remember { mutableStateOf("") }
    var addingSub by remember { mutableStateOf(false) }
    var tried by remember { mutableStateOf(false) }
    val taken = name.isNotBlank() && Catalog.all.any { it.parentKey == null && it.name.equals(name.trim(), true) }
    val nameErr = when { taken -> "There’s already a category called ${name.trim()}."; tried && name.isBlank() -> "Give it a name."; else -> null }
    val tint = Color(CategoryColors.tint(color) ?: 0xFFF1F2F4)
    fun commitSub() { subInput.trim().takeIf { it.isNotBlank() && subs.none { s -> s.equals(it, true) } }?.let { subs.add(it) }; subInput = "" }
    val ok = name.isNotBlank() && !taken && (subs.isNotEmpty() || subInput.isNotBlank())
    KSheet(onClose) { CanvasSized { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        L2SheetHead("New category", null, onClose)
        Spacer(Modifier.height(4.dp))
        L2Field(name, { name = it.take(24) }, "e.g. Pets", error = nameErr, fieldLabel = "Category name", label = "Category name") // E6 tone
        Spacer(Modifier.height(4.dp))
        T("Icon", 13, 400, L2.t3)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconChoices.take(6).forEach { ic ->
                val on = ic == icon
                Box(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(14.dp)).background(if (on) tint else L2.grey)
                    .then(if (on) Modifier.border(2.dp, L2.ink, RoundedCornerShape(14.dp)) else Modifier).clickable { icon = ic }, contentAlignment = Alignment.Center) {
                    Icon(iconVector(ic), null, tint = if (on) Color(CategoryColors.text(color)) else L2.ink, modifier = Modifier.size(20.dp))
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        T("Colour", 13, 400, L2.t3)
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            CategoryColors.palette.forEach { c ->
                val on = c == color
                Box(Modifier.size(38.dp).clip(CircleShape).then(if (on) Modifier.border(2.dp, L2.ink, CircleShape).padding(4.dp) else Modifier).clip(CircleShape).background(Color(c)).clickable { color = c })
            }
        }
        Spacer(Modifier.height(4.dp))
        Row { T("Subcategories", 13, 400, L2.t3); T(" · add at least one", 13, 400, L2.t4) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            subs.forEach { s -> Row(Modifier.height(38.dp).clip(CircleShape).background(L2.grey).clickable { subs.remove(s) }.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) { T(s, 14, 600, L2.ink) } }
            if (!addingSub) Row(Modifier.height(38.dp).clip(CircleShape).dashed().clickable { addingSub = true }.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(L2I.plus, null, tint = L2.ink, modifier = Modifier.size(14.dp)); T("Add", 14, 600, L2.ink)
            }
        }
        if (addingSub) {
            val f = remember { androidx.compose.ui.focus.FocusRequester() }
            LaunchedEffect(Unit) { kotlinx.coroutines.delay(100); runCatching { f.requestFocus() } }
            L2Field(subInput, { v -> if (v.endsWith(",")) commitSub() else subInput = v.take(24) }, "e.g. Vet", focusRequester = f,
                onDone = { commitSub() }, onFocus = { if (!it) { commitSub(); addingSub = false } })
        }
        Spacer(Modifier.height(8.dp))
        L2Button(if (name.isBlank()) "Create category" else "Create ${name.trim()}", enabled = ok) {
            tried = true
            if (ok) onCreate(name.trim(), icon, color, subs + listOfNotNull(subInput.trim().takeIf { it.isNotBlank() }))
        }
    } } }
}
