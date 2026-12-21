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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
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
import app.expenseslog.ui.kit.AppToast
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
    var editing by remember { mutableStateOf<String?>(null) }
    var flash by remember { mutableStateOf<String?>(null) } // the row just added or saved, tinted for a moment
    LaunchedEffect(flash) { if (flash != null) { kotlinx.coroutines.delay(1600); flash = null } }
    val cats = Catalog.expense(includeHidden = true)
    val shown = cats.filter { !it.hidden }
    val hidden = cats.filter { it.hidden } + Catalog.system(includeHidden = true).filter { it.key == "uncategorized" }
    val subCount = shown.sumOf { Catalog.subs(it.key).size }
    Column(Modifier.fillMaxSize().background(Color.White)) {
    Column(Modifier.weight(1f).statusBarsPadding().verticalScroll(rememberScrollState()).padding(start = 22.dp, end = 22.dp, top = 12.dp, bottom = 24.dp)) {
        L2Header("Categories", "${shown.size} categories · $subCount subcategories", close = false, onBack = onBack)
        Spacer(Modifier.height(16.dp))
        T("Drag to reorder. Tap one to change its name, icon or subcategories, or to hide it: hidden ones stay on old spends but aren’t offered for new ones.", 14, 400, L2.t2, lh = 1.5f)
        Spacer(Modifier.height(12.dp))
        ReorderColumn(shown, { it.key }, onReorder = { vm.reorder(it) }) { c, lifted, grip, long ->
            CatRow(c, lifted, c.name == flash, grip, long, onClick = { editing = c.key })
        }
        if (hidden.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            T("Hidden", 13, 600, L2.t2)
            // M3: what happens to spends in a hidden category.
            T("They don’t show when you pick a category. Spends already in them stay there and still count.", 13, 400, L2.t3, lh = 1.4f, modifier = Modifier.padding(top = 2.dp))
            Spacer(Modifier.height(6.dp))
            hidden.forEach { c ->
                Row(Modifier.fillMaxWidth().clickable(enabled = c.key != "uncategorized") { editing = c.key }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.graphicsLayer { alpha = .5f }.size(40.dp).clip(RoundedCornerShape(12.dp)).background(if (c.key == "uncategorized") L2.grey else catSoft(c.key)), contentAlignment = Alignment.Center) {
                        Icon(iconVector(Catalog.icon(c.key)), null, tint = app.expenseslog.ui.kit.catInk(c.key), modifier = Modifier.size(18.dp))
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        T(c.name, 17, 600, L2.t3, maxLines = 1); T("Kept on old spends, not offered for new ones", 13, 400, L2.t4, lh = 1.35f)
                    }
                    ShowButton { vm.setHidden(c.key, false) }
                }
            }
        }
    }
    Column(Modifier.fillMaxWidth().background(Color.White).navigationBarsPadding().padding(start = 22.dp, end = 22.dp, top = 12.dp, bottom = 22.dp)) { L2Button("New category") { creating = true } }
    }
    if (creating) NewCategorySheet(onClose = { creating = false }) { name, icon, color, subs ->
        vm.createCategory(name, icon, color, subs); creating = false; flash = name
        AppToast.show("Added $name. You can pick it when you add a spend.")
    }
    editing?.let { k -> Catalog.get(k)?.let { c ->
        CategoryForm(c, { editing = null }, onSave = { name, icon, color, new, gone -> vm.editCategory(k, name, icon, color, new, gone); editing = null; flash = name; AppToast.show("Saved $name") },
            onHide = {
                editing = null; vm.setHidden(k, !c.hidden)
                if (c.hidden) AppToast.show("${c.name} is back") else AppToast.showUndo("${c.name} is hidden. Past spends keep it.") { vm.setHidden(k, false) }
            }, onSubs = { editing = null; onOpen(k) })
    } }
}

@Composable
private fun CatRow(c: CategoryEntity, lifted: Boolean, flash: Boolean, grip: Modifier, long: Modifier, onClick: () -> Unit) {
    val bg by animateColorAsState(if (flash) Color(0xFFFFF1E8) else Color.White, tween(if (flash) 100 else 600), label = "lift")
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(if (lifted) 16.dp else 0.dp)).background(bg).then(long).clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            Grip(grip)
            Spacer(Modifier.width(4.dp))
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(catSoft(c.key)), contentAlignment = Alignment.Center) { Icon(iconVector(Catalog.icon(c.key)), null, tint = app.expenseslog.ui.kit.catInk(c.key), modifier = Modifier.size(18.dp)) }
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
    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 22.dp, end = 22.dp, top = 12.dp, bottom = 40.dp)) {
        L2Header(cat.name, subsLine(key), close = false, onBack = onBack)
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(L2.grey).padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(Color.White), contentAlignment = Alignment.Center) { Icon(iconVector(cat.icon), null, tint = app.expenseslog.ui.kit.catInk(key), modifier = Modifier.size(24.dp)) }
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
        L2Field(name, { name = it.take(30) }, "Name", fieldLabel = "Name", focusRequester = focus)
        app.expenseslog.ui.l2.UnderKeyboard { Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        L2Button(action, enabled = name.isNotBlank() && name.trim() != initial.trim() || (initial.isEmpty() && name.isNotBlank())) { onSave(name.trim()) }
        if (hide != null) L2Button(hide, L2Btn.TEXT, 48, onClick = onHide)
        } }
    } } }
}

/** 10.5 New category, from Settings and from onboarding. */
@Composable
fun NewCategorySheet(onClose: () -> Unit, onCreate: (String, String, Long, List<String>) -> Unit) =
    CategoryForm(null, onClose, onSave = { name, icon, color, subs, _ -> onCreate(name, icon, color, subs) })

/** F9: makes a category from inside a category picker; [onMade] gets its key once it exists. */
@Composable
fun NewCategoryHere(onClose: () -> Unit, onMade: (String) -> Unit) {
    val repo = (androidx.compose.ui.platform.LocalContext.current.applicationContext as app.expenseslog.ExpensesApp).repository
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    NewCategorySheet(onClose) { name, icon, color, subs ->
        if (!busy) { busy = true; scope.launch {
            val key = repo.createCategory(name, icon, color, subs)
            // Wait for the list on screen to have it, so it shows up already picked.
            kotlinx.coroutines.withTimeoutOrNull(2000) { snapshotFlow { Catalog.get(key) }.first { it != null } }
            onMade(key)
        } }
    }
}

/** F15 (5.6d, 5.6e): a subcategory made from inside a picker. It takes its category's icon and colour; [onMade] gets its key. */
@Composable
fun NewSubcategoryHere(cat: String, onClose: () -> Unit, onMade: (String) -> Unit) {
    val repo = (androidx.compose.ui.platform.LocalContext.current.applicationContext as app.expenseslog.ExpensesApp).repository
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    val catName = Catalog.categoryName(cat)
    val fg = app.expenseslog.ui.kit.catText(cat)
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(350); runCatching { focus.requestFocus() } }
    val ok = name.isNotBlank() && !busy
    fun make() { if (!ok) return; busy = true; scope.launch {
        val key = repo.addSubcategory(cat, name.trim())
        if (key != null) { kotlinx.coroutines.withTimeoutOrNull(2000) { snapshotFlow { Catalog.subs(cat).any { it.key == key } }.first { it } }; onMade(key) } else onClose()
    } }
    KSheet(onClose) { CanvasSized { Column(Modifier.imePadding(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        app.expenseslog.ui.l2.L2SheetHead("New subcategory", "Under $catName", onClose)
        Box(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 4.dp), contentAlignment = Alignment.Center) {
            Row(Modifier.height(40.dp).clip(CircleShape).background(catSoft(cat)).padding(start = 6.dp, end = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(28.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) { Icon(iconVector(Catalog.icon(cat)), null, tint = app.expenseslog.ui.kit.catInk(cat), modifier = Modifier.size(15.dp)) }
                T("$catName › " + name.trim().ifEmpty { "New" }, 15, 600, fg, maxLines = 1)
            }
        }
        app.expenseslog.ui.l2.L2Field(name, { name = it.take(30) }, "Like Snacks or Parking", fieldLabel = "Name", focusRequester = focus, onDone = { make() })
        T("It takes the icon and colour of $catName. You can rename or hide it later in Categories.", 13, 400, L2.t2, lh = 1.4f)
        L2Button(if (name.isBlank()) "Add subcategory" else "Add " + name.trim(), enabled = ok) { make() }
    } } }
}

/**
 * The one category form (P4), for New and Edit: a live preview, the name, an icon, a colour and the
 * subcategories. Only the name is needed. Taking a subcategory off an existing category hides it, so past
 * spends keep it. The button stays in view above the keyboard.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryForm(cat: CategoryEntity?, onClose: () -> Unit, onSave: (name: String, icon: String, color: Long, newSubs: List<String>, goneSubs: List<String>) -> Unit, onHide: (() -> Unit)? = null, onSubs: (() -> Unit)? = null) {
    class Sub(val key: String?, val name: String)
    var name by remember { mutableStateOf(cat?.name ?: "") }
    val icons = remember { if (cat != null && cat.icon !in IconChoices) (listOf(cat.icon) + IconChoices).take(12) else IconChoices }
    var icon by remember { mutableStateOf(cat?.icon ?: icons.first()) }
    val stored = cat?.let { CategoryColors.display(it.color) }
    val colours = remember { CategoryColors.palette.let { if (stored != null && stored !in it) listOf(stored) + it.dropLast(1) else it } }
    var color by remember { mutableStateOf(stored ?: colours[0]) }
    val subs = remember { mutableStateListOf<Sub>().apply { cat?.let { c -> addAll(Catalog.subs(c.key).map { Sub(it.key, it.name) }) } } }
    val gone = remember { mutableStateListOf<String>() }
    var subInput by remember { mutableStateOf("") }
    var addingSub by remember { mutableStateOf(false) }
    val taken = name.isNotBlank() && Catalog.all.any { it.parentKey == null && it.key != cat?.key && it.name.equals(name.trim(), true) }
    val tint = Color(CategoryColors.tint(color) ?: 0xFFF1F2F4); val fg = Color(color)
    fun commitSub() { subInput.trim().takeIf { it.isNotBlank() && subs.none { s -> s.name.equals(it, true) } }?.let { subs.add(Sub(null, it)) }; subInput = "" }
    val ok = name.isNotBlank() && !taken
    val nameFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    if (cat == null) LaunchedEffect(Unit) { kotlinx.coroutines.delay(350); runCatching { nameFocus.requestFocus() } }
    KSheet(onClose) { CanvasSized { Column(Modifier.imePadding(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        val typing = app.expenseslog.ui.l2.imeVisible()
        // F12: while the keyboard is up the buttons end the scrolling form instead of sitting on top of the keyboard.
        val buttons: @Composable () -> Unit = { Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            L2Button(if (cat == null) "Create" else "Save changes", enabled = ok) {
                if (ok) { commitSub(); onSave(name.trim(), icon, color, subs.filter { it.key == null }.map { it.name }, gone.toList()) }
            }
            if (cat != null && onHide != null) Box(Modifier.align(Alignment.CenterHorizontally).clip(CircleShape).clickable(onClick = onHide).padding(horizontal = 12.dp, vertical = 8.dp)) { T(if (cat.hidden) "Show this category again" else "Hide this category", 15, 600, if (cat.hidden) L2.ink else Color(0xFFB42318)) }
        } }
        L2SheetHead(if (cat == null) "New category" else "Edit category", null, onClose)
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // F11: a preview, not a field: the icon large and centred, the name under it in the category's colour.
            Column(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(68.dp).clip(RoundedCornerShape(22.dp)).background(tint), contentAlignment = Alignment.Center) { Icon(iconVector(icon), null, tint = fg, modifier = Modifier.size(32.dp)) }
                T(name.ifBlank { "Your category" }, 17, 600, if (name.isBlank()) L2.t4 else fg, maxLines = 1)
            }
            L2Field(name, { name = it.take(24) }, "Pets, Kids, Rent…", error = if (taken) "There’s already a category called ${name.trim()}." else null, fieldLabel = "Name", label = "Name", focusRequester = nameFocus)
            T("Icon", 13, 600, L2.t3)
            icons.chunked(6).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { ic ->
                    val on = ic == icon
                    Box(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(14.dp)).background(if (on) tint else L2.grey)
                        .then(if (on) Modifier.border(2.dp, fg, RoundedCornerShape(14.dp)) else Modifier).clickable { icon = ic }.semantics { contentDescription = "Icon $ic" + if (on) ", picked" else "" }, contentAlignment = Alignment.Center) {
                        Icon(iconVector(ic), null, tint = if (on) fg else L2.t2, modifier = Modifier.size(20.dp))
                    }
                }
            } }
            T("Colour", 13, 600, L2.t3)
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                colours.forEachIndexed { i, c ->
                    val on = c == color
                    Box(Modifier.size(38.dp).clip(CircleShape).then(if (on) Modifier.border(2.dp, Color(c), CircleShape).padding(4.dp) else Modifier).clip(CircleShape).background(Color(c)).clickable { color = c }.semantics { contentDescription = "Colour ${i + 1}" + if (on) ", picked" else "" })
                }
            }
            Row { T("Subcategories", 13, 600, L2.t3); T(" · optional", 13, 400, L2.t3) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                subs.forEach { s -> Row(Modifier.height(36.dp).clip(CircleShape).background(L2.grey).padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    T(s.name, 14, 500, L2.ink, maxLines = 1)
                    Box(Modifier.size(30.dp).clip(CircleShape).clickable { subs.remove(s); s.key?.let { gone.add(it) } }.semantics { contentDescription = "Remove ${s.name}" }, contentAlignment = Alignment.Center) { Icon(L2I.close, null, tint = L2.t2, modifier = Modifier.size(12.dp)) }
                } }
                if (!addingSub) Row(Modifier.height(36.dp).clip(CircleShape).dashed().clickable { addingSub = true }.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(L2I.plus, null, tint = L2.t2, modifier = Modifier.size(14.dp)); T("Add", 14, 600, L2.t2)
                }
            }
            if (addingSub) {
                val f = remember { androidx.compose.ui.focus.FocusRequester() }
                LaunchedEffect(Unit) { kotlinx.coroutines.delay(100); runCatching { f.requestFocus() } }
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    L2Field(subInput, { v -> if (v.endsWith(",")) { subInput = v.dropLast(1); commitSub() } else subInput = v.take(24) }, "Like Vet or Food", modifier = Modifier.weight(1f), fieldLabel = "New subcategory", label = "New subcategory", focusRequester = f, onDone = { commitSub() })
                    Box(Modifier.height(52.dp).clip(RoundedCornerShape(16.dp)).background(L2.ink).clickable { commitSub() }.padding(horizontal = 18.dp), contentAlignment = Alignment.Center) { T("Add", 15, 600, Color.White) }
                }
            }
            if (onSubs != null) T("Reorder or rename subcategories", 14, 600, L2.ink, modifier = Modifier.clip(CircleShape).clickable(onClick = onSubs).padding(vertical = 8.dp, horizontal = 4.dp))
            if (typing) buttons()
        }
        if (!typing) buttons()
    } } }
}
