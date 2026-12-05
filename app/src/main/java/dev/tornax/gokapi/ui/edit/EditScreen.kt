package dev.tornax.gokapi.ui.edit

import androidx.compose.ui.res.stringResource
import dev.tornax.gokapi.R
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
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
fun EditScreen(fileId: String, onClose: () -> Unit) {
    val vm = containerViewModel(key = "edit-$fileId") { EditViewModel(it, fileId) }
    val c = Gk.colors
    val scroll = rememberScrollState()
    var pickDate by remember { mutableStateOf(false) }

    LaunchedEffect(vm.error) {
        if (vm.error != null) scroll.animateScrollTo(scroll.maxValue)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .systemBarsPadding()
            .imePadding(),
    ) {
        GkTopBar(
            title = stringResource(R.string.edit_title),
            subtitle = vm.file?.name,
            navIcon = GkIcons.Close,
            navLabel = stringResource(R.string.nav_cancel),
            onNav = onClose,
        )
        if (vm.file == null) {
            Text(stringResource(R.string.file_missing), Modifier.padding(24.dp), fontSize = 15.sp, color = c.muted)
            return@Column
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scroll)
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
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
                    isError = vm.errorField == EditField.DOWNLOADS,
                )
            }
            ToggleSection(
                title = stringResource(R.string.expiry_title),
                subtitle = stringResource(R.string.edit_expiry_subtitle),
                checked = vm.expiry,
                onCheckedChange = { vm.expiry = it },
            ) {
                GkTextField(
                    value = Format.dateTime(vm.expiryEpoch),
                    onValueChange = {},
                    label = stringResource(R.string.field_stored_until),
                    small = true,
                    height = 48.dp,
                    isError = vm.errorField == EditField.EXPIRY,
                    onClick = { pickDate = true },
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
                    placeholder = stringResource(if (vm.hasExistingPassword) R.string.password_keep_placeholder else R.string.password_placeholder),
                    small = true,
                    height = 48.dp,
                    isPassword = true,
                    isError = vm.errorField == EditField.PASSWORD,
                )
            }

            vm.error?.let { ErrorCard(it, onClear = vm::clearError) }
        }

        PillButton(
            text = stringResource(R.string.save),
            onClick = { vm.save(onSaved = onClose) },
            loading = vm.saving,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
        )
    }

    if (pickDate) {
        DateTimePickerDialog(
            initialEpoch = vm.expiryEpoch,
            onDismiss = { pickDate = false },
            onPicked = {
                vm.expiryEpoch = it
                pickDate = false
                vm.clearError()
            },
        )
    }
}
