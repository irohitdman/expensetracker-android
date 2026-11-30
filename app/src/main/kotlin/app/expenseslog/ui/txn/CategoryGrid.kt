package app.expenseslog.ui.txn

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.expenseslog.data.CategoryEntity
import app.expenseslog.ui.Catalog
import app.expenseslog.ui.kit.CatIcon
import app.expenseslog.ui.kit.Chip
import app.expenseslog.ui.kit.VGap
import app.expenseslog.ui.theme.K
import app.expenseslog.ui.theme.KShape
import app.expenseslog.ui.theme.KType

/**
 * The category picker used in "Change category", "Add" and "Split": a 4-column grid of
 * round icons; the selected category's subcategories open in a tray under its row.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryGrid(
    categories: List<CategoryEntity>,
    selectedCat: String?,
    selectedSub: String?,
    onCat: (String) -> Unit,
    onSub: (String) -> Unit,
) {
    Column {
        categories.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { c ->
                    Column(
                        Modifier.weight(1f).clip(KShape.tile).clickable { onCat(c.key) }.padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CatIcon(c.key, 56.dp, ring = c.key == selectedCat)
                        VGap(6.dp)
                        Text(c.name, style = KType.meta.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium), color = K.ink, textAlign = TextAlign.Center, maxLines = 2)
                    }
                }
                repeat(4 - row.size) { Column(Modifier.weight(1f)) {} }
            }
            val open = row.firstOrNull { it.key == selectedCat }
            if (open != null) {
                val subs = Catalog.subs(open.key)
                if (subs.isNotEmpty()) {
                    Column(Modifier.padding(vertical = 8.dp).fillMaxWidth().clip(KShape.card).background(K.ground).padding(12.dp)) {
                        Text(open.name + " ›", style = KType.meta.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium), color = K.ink2)
                        VGap(8.dp)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            subs.forEach { s -> Chip(s.name, { onSub(s.key) }, selected = s.key == selectedSub, bg = K.card) }
                        }
                    }
                }
            }
        }
    }
}
