package dev.tornax.gokapi.ui.detail

import androidx.compose.ui.res.stringResource
import dev.tornax.gokapi.R
import android.content.ClipData
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tornax.gokapi.data.api.UiError
import dev.tornax.gokapi.data.api.dto.GokapiFile
import dev.tornax.gokapi.text.UiText
import dev.tornax.gokapi.ui.Format
import dev.tornax.gokapi.ui.components.ActionRow
import dev.tornax.gokapi.ui.components.ErrorCard
import dev.tornax.gokapi.ui.components.GkCard
import dev.tornax.gokapi.ui.components.GkToast
import dev.tornax.gokapi.ui.components.GkTopBar
import dev.tornax.gokapi.ui.components.SectionHeading
import dev.tornax.gokapi.ui.components.rememberToastState
import dev.tornax.gokapi.ui.containerViewModel
import dev.tornax.gokapi.ui.theme.GkIcons
import dev.tornax.gokapi.ui.theme.Gk

@Composable
fun DetailScreen(fileId: String, onBack: () -> Unit, onEdit: (String) -> Unit) {
    val vm = containerViewModel(key = "detail-$fileId") { DetailViewModel(it, fileId) }
    val file by vm.file.collectAsStateWithLifecycle()
    val c = Gk.colors
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val toast = rememberToastState()
    val scroll = rememberScrollState()
    var showQr by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(vm.error) {
        if (vm.error != null) scroll.animateScrollTo(scroll.maxValue)
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .systemBarsPadding(),
    ) {
        Column(Modifier.fillMaxSize()) {
            GkTopBar(title = stringResource(R.string.detail_title), navIcon = GkIcons.Back, navLabel = stringResource(R.string.nav_back), onNav = onBack)

            val f = file
            if (f == null) {
                Text(
                    stringResource(R.string.file_missing),
                    modifier = Modifier.padding(24.dp),
                    fontSize = 15.sp,
                    color = c.muted,
                )
                return@Column
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scroll)
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                InfoTable(f)

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeading(stringResource(R.string.detail_actions))
                    GkCard {
                        ActionRow(GkIcons.Link, stringResource(R.string.action_share_url), onClick = {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, f.urlDownload)
                                putExtra(Intent.EXTRA_TITLE, f.name)
                            }
                            context.startActivity(Intent.createChooser(send, context.getString(R.string.share_chooser)))
                        })
                        ActionRow(GkIcons.Zap, stringResource(R.string.action_copy_hot_url), onClick = {
                            if (f.urlHotlink.isBlank()) {
                                vm.showError(
                                    UiError(
                                        title = UiText.res(R.string.err_no_hotlink_title),
                                        detail = UiText.res(R.string.err_no_hotlink_detail),
                                        raw = "UrlHotlink is empty (IsPasswordProtected=${f.isPasswordProtected}, " +
                                            "RequiresClientSideDecryption=${f.requiresClientSideDecryption})",
                                    ),
                                )
                            } else {
                                clipboard.setText(AnnotatedString(f.urlHotlink))
                                toast.show(context.getString(R.string.toast_hot_url_copied))
                            }
                        })
                        ActionRow(GkIcons.Qr, stringResource(R.string.action_qr), onClick = { showQr = true })
                        ActionRow(
                            GkIcons.Share, stringResource(R.string.action_share),
                            loading = vm.busy == Busy.SHARE,
                            onClick = {
                                vm.prepareShare { uri, file ->
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = file.contentType.ifBlank { "application/octet-stream" }
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        putExtra(Intent.EXTRA_SUBJECT, file.name)
                                        clipData = ClipData.newRawUri(file.name, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(send, context.getString(R.string.share_chooser)))
                                }
                            },
                        )
                        ActionRow(
                            GkIcons.Download, stringResource(R.string.action_download),
                            loading = vm.busy == Busy.DOWNLOAD,
                            onClick = { vm.download { toast.show(context.getString(R.string.toast_saved_downloads)) } },
                        )
                        ActionRow(GkIcons.Edit, stringResource(R.string.action_edit), onClick = { onEdit(f.id) })
                        ActionRow(
                            GkIcons.Trash, stringResource(R.string.action_delete),
                            danger = true,
                            divider = false,
                            loading = vm.busy == Busy.DELETE,
                            onClick = { confirmDelete = true },
                        )
                    }
                }

                vm.error?.let { ErrorCard(it, onClear = vm::clearError) }
            }
        }

        GkToast(toast, Modifier.align(Alignment.BottomCenter))
    }

    val f = file
    if (showQr && f != null) {
        QrDialog(fileName = f.name, url = f.urlDownload, onDismiss = { showQr = false })
    }
    if (confirmDelete && f != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = c.surface,
            title = { Text(stringResource(R.string.delete_confirm_title), color = c.ink) },
            text = { Text(stringResource(R.string.delete_confirm_text, f.name), color = c.ink) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.delete(onDeleted = onBack)
                }) { Text(stringResource(R.string.action_delete), color = c.danger, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel), color = c.ink) }
            },
        )
    }
}

@Composable
private fun InfoTable(f: GokapiFile) {
    val c = Gk.colors
    val unlimited = stringResource(R.string.value_unlimited)
    val yes = stringResource(R.string.value_yes)
    val rows = buildList {
        add(R.string.row_filename to f.name)
        add(R.string.row_size to f.size.ifBlank { Format.bytes(f.sizeBytes) })
        add(R.string.row_downloads_remaining to if (f.unlimitedDownloads) unlimited else f.downloadsRemaining.toString())
        add(R.string.row_stored_until to if (f.unlimitedTime) unlimited else Format.dateTime(f.expireAt))
        add(R.string.row_downloads to f.downloadCount.toString())
        if (f.isPasswordProtected) add(R.string.row_password to yes)
        add(R.string.row_id to f.id)
    }
    GkCard {
        rows.forEachIndexed { index, (k, v) ->
            Row(Modifier.fillMaxWidth()) {
                Text(
                    stringResource(k),
                    modifier = Modifier
                        .weight(0.42f)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = c.muted,
                )
                Text(
                    v,
                    modifier = Modifier
                        .weight(0.58f)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = c.ink,
                )
            }
            if (index < rows.lastIndex) HorizontalDivider(color = c.line, thickness = 1.dp)
        }
    }
}
