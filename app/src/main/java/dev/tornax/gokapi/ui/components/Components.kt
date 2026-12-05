package dev.tornax.gokapi.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import dev.tornax.gokapi.R
import dev.tornax.gokapi.data.api.UiError
import dev.tornax.gokapi.text.asString
import dev.tornax.gokapi.ui.theme.GkIcons
import dev.tornax.gokapi.ui.theme.Gk
import dev.tornax.gokapi.ui.theme.Inter
import kotlinx.coroutines.delay

/** Top bar of sub screens: 48 dp round nav button + title (+ optional subtitle). */
@Composable
fun GkTopBar(
    title: String,
    navIcon: ImageVector,
    navLabel: String,
    onNav: () -> Unit,
    subtitle: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClickLabel = navLabel, onClick = onNav)
                .semantics { contentDescription = navLabel },
            contentAlignment = Alignment.Center,
        ) {
            Icon(navIcon, contentDescription = null, tint = Gk.colors.ink)
        }
        Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Gk.colors.ink)
            if (subtitle != null) {
                Text(
                    subtitle,
                    fontSize = 13.sp,
                    color = Gk.colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** 52 dp high pill button in accent colour. */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null,
) {
    val accent = Gk.colors.accent
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(if (enabled) accent else accent.copy(alpha = 0.5f))
            .clickable(enabled = enabled && !loading, role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
            Spacer(Modifier.width(10.dp))
        } else if (icon != null) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(text, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Text field from the login / edit screens (label above, 12 dp radius, red when invalid). */
@Composable
fun GkTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    helper: String? = null,
    isError: Boolean = false,
    height: Dp = 52.dp,
    small: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false,
    /** With [isPassword]: show an eye at the end that toggles between dots and plain text. */
    revealable: Boolean = false,
    readOnly: Boolean = false,
    onClick: (() -> Unit)? = null,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val c = Gk.colors
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val borderColor = when {
        isError -> c.danger
        focused -> c.accent
        else -> c.field
    }
    val borderWidth = if (focused && !isError) 2.dp else 1.dp
    var revealed by rememberSaveable { mutableStateOf(false) }
    val hidden = isPassword && !(revealable && revealed)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(if (small) 6.dp else 8.dp)) {
        Text(
            label,
            fontSize = if (small) 13.sp else 14.sp,
            fontWeight = if (small) FontWeight.Medium else FontWeight.SemiBold,
            color = if (isError) c.danger else if (small) c.muted else c.ink,
        )
        val shape = RoundedCornerShape(12.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .clip(shape)
                .background(c.surface)
                .border(borderWidth, borderColor, shape)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(horizontal = if (small) 14.dp else 16.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (onClick != null) {
                Text(
                    value.ifEmpty { placeholder },
                    fontSize = 16.sp,
                    color = if (value.isEmpty()) c.muted else if (isError) c.danger else c.ink,
                )
            } else {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    readOnly = readOnly,
                    interactionSource = interaction,
                    textStyle = TextStyle(
                        fontFamily = Inter,
                        fontSize = 16.sp,
                        color = if (isError) c.danger else c.ink,
                    ),
                    cursorBrush = SolidColor(c.accent),
                    visualTransformation = if (hidden) PasswordVisualTransformation() else VisualTransformation.None,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (isPassword) KeyboardType.Password else keyboardType,
                        autoCorrectEnabled = false,
                    ),
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = if (isPassword && revealable) 32.dp else 0.dp),
                    decorationBox = { inner ->
                        if (value.isEmpty()) {
                            Text(placeholder, fontSize = 16.sp, color = c.muted)
                        }
                        inner()
                    },
                )
                if (isPassword && revealable) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .offset(x = 8.dp)
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable { revealed = !revealed },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (hidden) GkIcons.EyeClosed else GkIcons.Eye,
                            contentDescription = stringResource(if (hidden) R.string.secret_show else R.string.secret_hide),
                            tint = c.muted,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
        if (helper != null) {
            Text(helper, fontSize = 13.sp, color = c.muted)
        }
    }
}

/** Red error card with „Clear error“ and „Copy to clipboard“. */
@Composable
fun ErrorCard(error: UiError, onClear: () -> Unit, modifier: Modifier = Modifier) {
    val c = Gk.colors
    val clipboard = LocalClipboardManager.current
    var copied by remember(error) { mutableStateOf(false) }
    val title = error.title.asString()
    val detail = error.detail.asString()
    val errorState = stringResource(R.string.error_state)
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.dangerBg)
            .border(1.dp, c.dangerLine, shape)
            .padding(16.dp)
            .semantics { role = Role.Image; stateDescription = errorState },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(GkIcons.Alert, contentDescription = null, tint = c.danger, modifier = Modifier.size(22.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.danger)
                Text(detail, fontSize = 14.sp, lineHeight = 20.sp, color = c.ink)
                Text(error.raw, fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = c.muted)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) {
            Box(
                modifier = Modifier
                    .height(44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(c.surface)
                    .border(1.dp, c.dangerLine, RoundedCornerShape(22.dp))
                    .clickable(role = Role.Button, onClick = onClear)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.error_clear), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.danger)
            }
            Row(
                modifier = Modifier
                    .height(44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(c.dangerButton)
                    .clickable(role = Role.Button) {
                        clipboard.setText(AnnotatedString("$title\n$detail\n${error.raw}"))
                        copied = true
                    }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(GkIcons.Copy, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Text(
                    stringResource(if (copied) R.string.error_copied else R.string.error_copy),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                )
            }
        }
    }
}

/** Switch from the design: 52×32 track, 24 dp white thumb. */
@Composable
fun GkSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, label: String) {
    val c = Gk.colors
    val offset by animateDpAsState(if (checked) 20.dp else 0.dp, label = "thumb")
    val onText = stringResource(R.string.switch_on)
    val offText = stringResource(R.string.switch_off)
    Box(
        modifier = Modifier
            .width(52.dp)
            .height(32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (checked) c.accent else c.off)
            .clickable(role = Role.Switch, onClickLabel = label) { onCheckedChange(!checked) }
            .semantics {
                contentDescription = label
                stateDescription = if (checked) onText else offText
            }
            .padding(4.dp),
    ) {
        Box(
            modifier = Modifier
                .padding(start = offset)
                .size(24.dp)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

/** White card with title, subtitle, switch – and [content] when switched on. */
@Composable
fun ToggleSection(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = Gk.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(c.surface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.ink)
                Text(subtitle, fontSize = 13.sp, color = c.muted)
            }
            GkSwitch(checked = checked, onCheckedChange = onCheckedChange, label = title)
        }
        if (checked) content()
    }
}

/** Container for list rows (white, 16 dp radius). */
@Composable
fun GkCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Gk.colors.surface),
        content = content,
    )
}

/** Row in the „Aktionen“ list of the details screen. */
@Composable
fun ActionRow(
    icon: ImageVector,
    text: String,
    onClick: () -> Unit,
    danger: Boolean = false,
    divider: Boolean = true,
    loading: Boolean = false,
    enabled: Boolean = true,
) {
    val c = Gk.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(enabled = enabled && !loading, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp).padding(2.dp),
                color = c.accent,
                strokeWidth = 2.dp,
            )
        } else {
            Icon(
                icon,
                contentDescription = null,
                tint = if (danger) c.danger else c.accent,
                modifier = Modifier.size(22.dp),
            )
        }
        Text(
            text,
            fontSize = 16.sp,
            fontWeight = if (danger) FontWeight.SemiBold else FontWeight.Normal,
            color = if (danger) c.danger else if (enabled) c.ink else c.muted,
        )
    }
    if (divider) HorizontalDivider(color = c.line, thickness = 1.dp)
}

/** Dark toast at the bottom („URL in die Zwischenablage kopiert“). */
class ToastState {
    var message by mutableStateOf<String?>(null)
        private set
    private var serial by mutableStateOf(0)

    fun show(text: String) {
        message = text
        serial++
    }

    @Composable
    internal fun AutoHide() {
        LaunchedEffect(serial) {
            if (message != null) {
                delay(2500)
                message = null
            }
        }
    }
}

@Composable
fun rememberToastState() = remember { ToastState() }

@Composable
fun GkToast(state: ToastState, modifier: Modifier = Modifier) {
    state.AutoHide()
    val c = Gk.colors
    var last by remember { mutableStateOf("") }
    state.message?.let { last = it }
    AnimatedVisibility(
        visible = state.message != null,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .padding(PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp))
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .shadow(12.dp, RoundedCornerShape(12.dp))
                .clip(RoundedCornerShape(12.dp))
                .background(c.toastBg)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(GkIcons.Check, contentDescription = null, tint = c.toastCheck, modifier = Modifier.size(20.dp))
            Text(last, color = Color.White, fontSize = 14.sp)
        }
    }
}

/** Uppercase section heading („AKTIONEN“). */
@Composable
fun SectionHeading(text: String) {
    Text(
        text.uppercase(),
        modifier = Modifier.padding(horizontal = 4.dp),
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.78.sp,
        color = Gk.colors.muted,
    )
}
