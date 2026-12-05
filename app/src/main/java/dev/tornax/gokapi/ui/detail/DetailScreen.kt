package dev.tornax.gokapi.ui.detail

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
            GkTopBar(title = "Details", navIcon = GkIcons.Back, navLabel = "Zurück", onNav = onBack)

            val f = file
            if (f == null) {
                Text(
                    "Diese Datei ist nicht mehr vorhanden.",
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
                    SectionHeading("Aktionen")
                    GkCard {
                        ActionRow(GkIcons.Link, "Copy URL", onClick = {
                            clipboard.setText(AnnotatedString(f.urlDownload))
                            toast.show("URL in die Zwischenablage kopiert")
                        })
                        ActionRow(GkIcons.Zap, "Copy Hot URL", onClick = {
                            if (f.urlHotlink.isBlank()) {
                                vm.showError(
                                    UiError(
                                        title = "Keine Hot URL verfügbar",
                                        detail = "Für passwortgeschützte oder Ende-zu-Ende-verschlüsselte Dateien " +
                                            "erzeugt Gokapi keine Hot URL. Nutze stattdessen „Copy URL“.",
                                        raw = "UrlHotlink is empty (IsPasswordProtected=${f.isPasswordProtected}, " +
                                            "RequiresClientSideDecryption=${f.requiresClientSideDecryption})",
                                    ),
                                )
                            } else {
                                clipboard.setText(AnnotatedString(f.urlHotlink))
                                toast.show("Hot URL in die Zwischenablage kopiert")
                            }
                        })
                        ActionRow(GkIcons.Qr, "QR-Code", onClick = { showQr = true })
                        ActionRow(
                            GkIcons.Mail, "Email",
                            loading = vm.busy == Busy.EMAIL,
                            onClick = {
                                vm.prepareEmail { uri, file ->
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = file.contentType.ifBlank { "application/octet-stream" }
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        putExtra(Intent.EXTRA_SUBJECT, file.name)
                                        clipData = ClipData.newRawUri(file.name, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(send, "Senden mit"))
                                }
                            },
                        )
                        ActionRow(
                            GkIcons.Download, "Download",
                            loading = vm.busy == Busy.DOWNLOAD,
                            onClick = { vm.download { toast.show("In „Downloads“ gespeichert") } },
                        )
                        ActionRow(GkIcons.Edit, "Edit", onClick = { onEdit(f.id) })
                        ActionRow(
                            GkIcons.Trash, "Delete",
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
            title = { Text("Datei löschen?", color = c.ink) },
            text = { Text("„${f.name}“ wird vom Server gelöscht. Der Download-Link funktioniert danach nicht mehr.", color = c.ink) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.delete(onDeleted = onBack)
                }) { Text("Delete", color = c.danger, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Abbrechen", color = c.ink) }
            },
        )
    }
}

@Composable
private fun InfoTable(f: GokapiFile) {
    val c = Gk.colors
    val rows = buildList {
        add("Filename" to f.name)
        add("Size" to f.size.ifBlank { Format.bytes(f.sizeBytes) })
        add("Download remaining" to if (f.unlimitedDownloads) "Unbegrenzt" else f.downloadsRemaining.toString())
        add("Stored until" to if (f.unlimitedTime) "Unbegrenzt" else Format.dateTime(f.expireAt))
        add("Downloads" to f.downloadCount.toString())
        if (f.isPasswordProtected) add("Password" to "Ja")
        add("ID" to f.id)
    }
    GkCard {
        rows.forEachIndexed { index, (k, v) ->
            Row(Modifier.fillMaxWidth()) {
                Text(
                    k,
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
