package app.expenseslog.ui.l2

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.expenseslog.ui.canvas.T
import app.expenseslog.ui.theme.Geist
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** E6 tone colours (boards TF-C-States, TF-C-NewCat). */
object Tone {
    val rest = Color(0xFFEAECEF); val focused = Color(0xFFDFE2E7); val error = Color(0xFFFCE9E6)
    val errorText = Color(0xFFB42318); val label = Color(0xFF6B7280); val placeholder = Color(0xFF8E95A2); val clear = Color(0xFF8A919C)
}

/**
 * The one L2 text field, E6 direction C "tone": no outline in any state. Rest: fill #EAECEF, radius 16, 52 high,
 * text 16/500, [fieldLabel] above in 13/500 #6B7280, placeholder #8E95A2. Focused: fill #DFE2E7, the label turns
 * ink at 600, an orange 2 dp caret, and a clear × (24 dp #8A919C circle, 44 dp tap area) only while there is
 * text. Filled, not focused: back to #EAECEF with ink text and no ×. Error: fill #FCE9E6, the label and a
 * one-line hint in #B42318, and an alert-circle on the right. Multiline (notes): min height 96 by default.
 * Whatever is typed counts straight away (P4): [onChange] fires on every key, nothing waits for Done, and the
 * field scrolls into view above the keyboard when focused.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun L2Field(
    value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier,
    size: Int = 16, weight: Int = 500, error: String? = null, singleLine: Boolean = true, minLines: Int = 1,
    restBg: Color = Tone.rest, leading: ImageVector? = null, focusRequester: FocusRequester? = null,
    capitalize: Boolean = true, imeAction: ImeAction = ImeAction.Done, keyboardType: androidx.compose.ui.text.input.KeyboardType = androidx.compose.ui.text.input.KeyboardType.Text,
    password: Boolean = false, onDone: (() -> Unit)? = null, onFocus: (Boolean) -> Unit = {}, label: String = placeholder,
    fieldLabel: String? = null, minHeight: Int = 96, below: (@Composable () -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val bring = remember { BringIntoViewRequester() }
    val bg by animateColorAsState(when { error != null -> Tone.error; focused -> Tone.focused; else -> restBg }, tween(150), label = "fbg")
    val labelColor by animateColorAsState(when { error != null -> Tone.errorText; focused -> L2.ink; else -> Tone.label }, tween(150), label = "flc")
    val ph by animateFloatAsState(if (focused) .6f else 1f, tween(150), label = "ph")
    val style = TextStyle(fontFamily = Geist, fontSize = size.sp, fontWeight = FontWeight(weight), color = L2.ink, lineHeight = (size * 1.4f).sp)
    Column(modifier.bringIntoViewRequester(bring), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (fieldLabel != null) T(fieldLabel, 13, if (focused || error != null) 600 else 500, labelColor, modifier = Modifier.padding(horizontal = 4.dp))
        Row(
            Modifier.fillMaxWidth().heightIn(min = if (singleLine) 52.dp else minHeight.dp).clip(RoundedCornerShape(16.dp)).background(bg)
                .padding(start = if (leading != null) 14.dp else 16.dp, end = if (singleLine) 2.dp else 6.dp),
            verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (leading != null) Icon(leading, null, tint = L2.t2, modifier = Modifier.size(18.dp))
            Box(Modifier.weight(1f).padding(vertical = if (singleLine) 0.dp else 15.dp), contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart) {
                if (value.isEmpty()) T(placeholder, size, 500, Tone.placeholder, maxLines = if (singleLine) 1 else Int.MAX_VALUE, modifier = Modifier.graphicsLayer { alpha = ph })
                BasicTextField(
                    value, onChange, singleLine = singleLine, minLines = if (singleLine) 1 else minLines, textStyle = style, cursorBrush = SolidColor(L2.orange),
                    visualTransformation = if (password) androidx.compose.ui.text.input.PasswordVisualTransformation() else VisualTransformation.None,
                    keyboardOptions = KeyboardOptions(capitalization = if (capitalize) KeyboardCapitalization.Sentences else KeyboardCapitalization.None, imeAction = imeAction, keyboardType = keyboardType),
                    keyboardActions = KeyboardActions(onDone = { onDone?.invoke(); defaultKeyboardAction(ImeAction.Done) }, onSearch = { onDone?.invoke(); defaultKeyboardAction(ImeAction.Search) }),
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = label }
                        .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                        .onFocusChanged { f ->
                            if (f.isFocused != focused) { focused = f.isFocused; onFocus(f.isFocused) }
                            if (f.isFocused) scope.launch { delay(300); bring.bringIntoView() }
                        },
                )
            }
            when {
                error != null -> Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { Icon(L2I.alert, null, tint = Tone.errorText, modifier = Modifier.size(20.dp)) }
                focused && value.isNotEmpty() -> Box(Modifier.size(44.dp).clip(CircleShape).clickable { onChange("") }.semantics { contentDescription = "Clear" }, contentAlignment = Alignment.Center) {
                    Box(Modifier.size(24.dp).clip(CircleShape).background(Tone.clear), contentAlignment = Alignment.Center) { Icon(L2I.close, null, tint = Color.White, modifier = Modifier.size(12.dp)) }
                }
                singleLine -> Box(Modifier.size(10.dp))
            }
        }
        if (error != null) T(error, 13, 400, Tone.errorText, maxLines = 1, modifier = Modifier.padding(horizontal = 4.dp))
        below?.invoke()
    }
}

/** True while the soft keyboard is up (P4: the Save bar hides only then, and comes back when it closes). */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun imeVisible(): Boolean = androidx.compose.foundation.layout.WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0

/** F12: a sheet's bottom buttons aren't lifted with the keyboard; they come back when it closes. */
@Composable
fun UnderKeyboard(content: @Composable () -> Unit) { if (!imeVisible()) content() }

/** Clears focus when the keyboard is closed by Back or the system, so a field never stays "half editing". */
@Composable
fun ClearFocusWhenImeCloses() {
    val ime = imeVisible()
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    var was by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(ime) { if (was && !ime) focus.clearFocus(); was = ime }
}
