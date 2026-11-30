package app.expenseslog.ui.today

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.expenseslog.ui.Money
import app.expenseslog.ui.theme.K
import app.expenseslog.ui.theme.KType

/** "₹1,544" with a small raised rupee sign, as in the designs. */
@Composable
fun Rupees(rupees: Long, size: Int = 52, color: Color = K.ink, mono: Boolean = false) {
    val hero = if (mono) KType.heroMono else KType.hero
    Row(verticalAlignment = Alignment.Top) {
        Text("₹", style = hero.copy(fontSize = (size * 0.42).sp, lineHeight = (size * 0.5).sp, fontWeight = FontWeight.Medium),
            color = color, modifier = Modifier.padding(top = (size * 0.12).dp, end = 2.dp))
        Text(Money.group(rupees), style = hero.copy(fontSize = size.sp, lineHeight = (size + 6).sp), color = color)
    }
}
