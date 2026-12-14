package app.dreamesimple

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/** When true nothing pulses or moves on its own. The tests that draw the screens use it, and it is the right thing for people who dislike motion. */
val LocalReduceMotion = androidx.compose.runtime.compositionLocalOf { false }

private val CardShape = RoundedCornerShape(28.dp)
private val ButtonShape = RoundedCornerShape(26.dp)

/**
 * A single line of text that is made smaller, down to [minSize], until it fits the width it is given.
 * The size is worked out by measuring the text once, so it does not jump around or wrap in the middle of a word.
 */
@Composable
fun FitText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    minSize: TextUnit = 14.sp,
    textAlign: TextAlign? = null,
) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val available = constraints.maxWidth
        var size = style.fontSize
        if (constraints.hasBoundedWidth) {
            while (size > minSize &&
                measurer.measure(text, style.copy(fontSize = size), maxLines = 1, softWrap = false).size.width > available
            ) {
                size = size * 0.94f
            }
        }
        Text(
            text = text,
            style = style.copy(fontSize = if (size < minSize) minSize else size),
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = textAlign,
            modifier = if (textAlign != null) Modifier.fillMaxWidth() else Modifier,
        )
    }
}

/** A large, filled button for the main thing to do on a screen. */
@Composable
fun BigButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    danger: Boolean = false,
) {
    val container = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val content = if (danger) readableOn(container) else MaterialTheme.colorScheme.onPrimary
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = 76.dp),
        shape = ButtonShape,
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp, pressedElevation = 1.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
    ) {
        FitText(text, MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

/** A large button with a soft tinted fill, for things that are not the main action. */
@Composable
fun BigOutlinedButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 72.dp),
        shape = ButtonShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.primary,
        ),
        elevation = ButtonDefaults.buttonElevation(0.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    ) {
        FitText(text, MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

/** The robot's name on one line, with the battery beside it. */
@Composable
fun RobotHeader(name: String, battery: Int?, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.your_robot),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
            )
            FitText(
                name.ifBlank { "Robot" },
                MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                minSize = 20.sp,
            )
        }
        BatteryBadge(battery)
    }
}

@Composable
fun BatteryBadge(battery: Int?) {
    val low = battery != null && battery <= 20
    val container = if (low) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primaryContainer
    val content = if (low) Color.White else MaterialTheme.colorScheme.onPrimaryContainer
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(container)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            if (battery == null) "?" else "$battery%",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = content,
        )
        Text(stringResource(R.string.battery_word), style = MaterialTheme.typography.bodySmall, color = content.copy(alpha = 0.85f))
    }
}

/** A coloured strip for something the person should notice. */
@Composable
fun Banner(text: String, color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .padding(start = 14.dp, end = 4.dp)
                .size(width = 6.dp, height = 36.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color),
        )
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
        )
    }
}

/** The battery in the dark band at the top of the main screen. */
@Composable
fun BatteryPill(battery: Int?) {
    val low = battery != null && battery <= 20
    val container = if (low) MaterialTheme.colorScheme.error else Color.White.copy(alpha = 0.14f)
    val content = if (low) readableOn(MaterialTheme.colorScheme.error) else HeroText
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(container)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            if (battery == null) stringResource(R.string.battery_unknown) else stringResource(R.string.battery_pill, battery),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = content,
        )
    }
}

/** One of the two plain text buttons at the bottom of the main screen. */
@Composable
fun FooterButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .heightIn(min = 64.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** A shortcut as a row: its name and "Cosa fa" on the left, a big "Avvia" pill on the right. */
@Composable
fun ShortcutRow(
    name: String,
    enabled: Boolean,
    showDivider: Boolean,
    onStart: () -> Unit,
    onInfo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val whatItDoes = stringResource(R.string.cd_what_it_does, name)
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                Box(
                    Modifier
                        .heightIn(min = 48.dp)
                        .clickable(onClick = onInfo)
                        .semantics { contentDescription = whatItDoes },
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        stringResource(R.string.what_it_does),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        textDecoration = TextDecoration.Underline,
                    )
                }
            }
            Button(
                onClick = onStart,
                enabled = enabled,
                modifier = Modifier.widthIn(min = 116.dp).heightIn(min = 64.dp),
                shape = RoundedCornerShape(32.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                elevation = ButtonDefaults.buttonElevation(0.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Text(stringResource(R.string.btn_start), style = MaterialTheme.typography.labelLarge)
            }
        }
        if (showDivider) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)))
        }
    }
}

/** Asks before doing something. "Sì" comes first and is the filled button; "Annulla" is always easy to reach. */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    Dialog(onDismissRequest = onCancel) {
        Card(
            shape = RoundedCornerShape(32.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface),
        ) {
            Column(Modifier.padding(26.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(message, style = MaterialTheme.typography.bodyLarge)
                BigButton(confirmText, onConfirm)
                BigOutlinedButton(stringResource(R.string.btn_cancel), onCancel, Modifier.fillMaxWidth())
            }
        }
    }
}

/** A card with a short heading and a line of text. */
@Composable
fun InfoCard(title: String, text: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f))
            Text(text, style = MaterialTheme.typography.titleLarge)
        }
    }
}
