package dev.tornax.gokapi.ui.upload

import androidx.compose.ui.res.stringResource
import dev.tornax.gokapi.R
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.tornax.gokapi.ui.Format
import dev.tornax.gokapi.ui.components.ErrorCard
import dev.tornax.gokapi.ui.components.GkTextField
import dev.tornax.gokapi.ui.components.GkTopBar
import dev.tornax.gokapi.ui.components.PillButton
import dev.tornax.gokapi.ui.components.ToggleSection
import dev.tornax.gokapi.ui.containerViewModel
import dev.tornax.gokapi.ui.theme.GkIcons
import dev.tornax.gokapi.ui.theme.Gk

@Composable
fun UploadScreen(onClose: () -> Unit, onUploaded: () -> Unit) {
    val vm = containerViewModel { UploadViewModel(it) }
    val c = Gk.colors
    val scroll = rememberScrollState()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.select(uri)
    }
    val uploading = vm.progress != null

    LaunchedEffect(Unit) {
        if (vm.autoOpenPicker && vm.selected == null) {
            vm.pickerOpened()
            picker.launch(arrayOf("*/*"))
        }
    }
    LaunchedEffect(vm.error) {
        if (vm.error != null) scroll.animateScrollTo(scroll.maxValue)
    }
    BackHandler(enabled = uploading) { vm.cancel() }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .systemBarsPadding()
            .imePadding(),
    ) {
        GkTopBar(
            title = stringResource(R.string.upload_title),
            navIcon = GkIcons.Close,
            navLabel = stringResource(R.string.nav_cancel),
            onNav = {
                vm.cancel()
                onClose()
            },
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scroll)
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FileCard(
                name = vm.selected?.name,
                size = vm.selected?.size,
                enabled = !uploading,
                onChange = { picker.launch(arrayOf("*/*")) },
            )
            ToggleSection(
                title = stringResource(R.string.limit_title),
                subtitle = stringResource(R.string.limit_subtitle),
                checked = vm.limitDownloads,
                onCheckedChange = { vm.limitDownloads = it },
            ) {
                GkTextField(
                    value = vm.downloads,
                    onValueChange = { v -> vm.downloads = v.filter(Char::isDigit).take(9) },
                    label = stringResource(R.string.field_allowed_downloads),
                    small = true,
                    height = 48.dp,
                    keyboardType = KeyboardType.Number,
                    isError = vm.errorField == UploadField.DOWNLOADS,
                )
            }
            ToggleSection(
                title = stringResource(R.string.expiry_title),
                subtitle = stringResource(R.string.upload_expiry_subtitle),
                checked = vm.expiry,
                onCheckedChange = { vm.expiry = it },
            ) {
                GkTextField(
                    value = vm.expiryDays,
                    onValueChange = { v -> vm.expiryDays = v.filter(Char::isDigit).take(6) },
                    label = stringResource(R.string.field_expiry_days),
                    small = true,
                    height = 48.dp,
                    keyboardType = KeyboardType.Number,
                    isError = vm.errorField == UploadField.EXPIRY,
                )
            }
            ToggleSection(
                title = stringResource(R.string.password_title),
                subtitle = stringResource(R.string.password_subtitle),
                checked = vm.usePassword,
                onCheckedChange = { vm.usePassword = it },
            ) {
                GkTextField(
                    value = vm.password,
                    onValueChange = { vm.password = it },
                    label = stringResource(R.string.field_password),
                    placeholder = stringResource(R.string.password_placeholder),
                    small = true,
                    height = 48.dp,
                    isPassword = true,
                    isError = vm.errorField == UploadField.PASSWORD,
                )
            }

            vm.error?.let { ErrorCard(it, onClear = vm::clearError) }
        }

        Column(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            vm.progress?.let { p ->
                LinearProgressIndicator(
                    progress = { p },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = c.accent,
                    trackColor = c.soft,
                    drawStopIndicator = {},
                )
            }
            PillButton(
                text = vm.progress?.let { stringResource(R.string.upload_progress, (it * 100).toInt()) } ?: stringResource(R.string.upload_button),
                icon = GkIcons.Upload,
                loading = uploading,
                enabled = vm.selected != null,
                onClick = { vm.upload { onUploaded() } },
            )
        }
    }
}

@Composable
private fun FileCard(name: String?, size: Long?, enabled: Boolean, onChange: () -> Unit) {
    val c = Gk.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(c.surface)
            .clickable(enabled = enabled && name == null, onClick = onChange)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(c.soft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(GkIcons.FileOutline, contentDescription = null, tint = c.accent, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                name ?: stringResource(R.string.upload_no_file),
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = if (name == null) c.muted else c.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                size?.let { Format.bytes(it) } ?: stringResource(R.string.upload_tap_to_choose),
                fontSize = 13.sp,
                color = c.muted,
            )
        }
        Box(
            modifier = Modifier
                .height(44.dp)
                .clip(RoundedCornerShape(22.dp))
                .clickable(enabled = enabled, role = Role.Button, onClick = onChange)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                stringResource(if (name == null) R.string.upload_choose else R.string.upload_change),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) c.accentText else c.muted,
            )
        }
    }
}
