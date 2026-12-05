package dev.tornax.gokapi.ui.files

import androidx.compose.ui.res.stringResource
import dev.tornax.gokapi.R
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tornax.gokapi.data.api.dto.GokapiFile
import dev.tornax.gokapi.ui.components.ErrorCard
import dev.tornax.gokapi.ui.containerViewModel
import dev.tornax.gokapi.ui.theme.GkIcons
import dev.tornax.gokapi.ui.theme.Gk
import dev.tornax.gokapi.ui.theme.Inter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilesScreen(
    onOpenFile: (String) -> Unit,
    onUpload: () -> Unit,
    onLoggedOut: () -> Unit,
) {
    val vm = containerViewModel { FilesViewModel(it) }
    val c = Gk.colors
    val uploadDescription = stringResource(R.string.files_upload_description)
    val files by vm.files.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .systemBarsPadding(),
    ) {
        Column(Modifier.fillMaxSize()) {
            // Header
            Column(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.files_title), fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.48).sp, color = c.ink)
                    Text(
                        vm.serverUrl,
                        fontSize = 13.sp,
                        color = c.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                SearchField(query = query, onQueryChange = { vm.query.value = it })
            }

            PullToRefreshBox(
                isRefreshing = vm.refreshing && files != null,
                onRefresh = vm::refresh,
                modifier = Modifier.weight(1f),
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 112.dp),
                ) {
                    vm.error?.let { err ->
                        item(key = "error") {
                            ErrorCard(err, onClear = vm::clearError, modifier = Modifier.padding(bottom = 12.dp))
                        }
                    }
                    val list = files
                    when {
                        list == null && vm.refreshing -> item(key = "loading") {
                            Box(Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = c.accent)
                            }
                        }

                        list.isNullOrEmpty() && vm.error == null -> item(key = "empty") {
                            Text(
                                stringResource(if (query.isBlank()) R.string.files_empty else R.string.files_no_match),
                                modifier = Modifier.fillMaxWidth().padding(top = 32.dp),
                                textAlign = TextAlign.Center,
                                fontSize = 15.sp,
                                color = c.muted,
                            )
                        }

                        list != null -> itemsIndexed(list, key = { _, f -> f.id }) { index, file ->
                            FileRow(
                                file = file,
                                first = index == 0,
                                last = index == list.lastIndex,
                                onClick = { onOpenFile(file.id) },
                            )
                        }
                    }
                }
            }
        }

        // Logout (top right)
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 12.dp, end = 16.dp)
                .height(44.dp)
                .clip(RoundedCornerShape(22.dp))
                .clickable(role = Role.Button) { vm.logout(onLoggedOut) }
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(GkIcons.Logout, contentDescription = null, tint = c.accentText, modifier = Modifier.size(20.dp))
            Text(stringResource(R.string.files_logout), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.accentText)
        }

        // Upload FAB
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 28.dp)
                .size(64.dp)
                .shadow(16.dp, RoundedCornerShape(20.dp), ambientColor = Color(0x3815171C), spotColor = Color(0x3815171C))
                .clip(RoundedCornerShape(20.dp))
                .background(c.accent)
                .clickable(role = Role.Button, onClick = onUpload)
                .semantics { contentDescription = uploadDescription },
            contentAlignment = Alignment.Center,
        ) {
            Icon(GkIcons.Plus, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
        }
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    val c = Gk.colors
    val searchDescription = stringResource(R.string.files_search_description)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(c.search)
            .padding(start = 16.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(GkIcons.Search, contentDescription = null, tint = c.muted, modifier = Modifier.size(20.dp))
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = TextStyle(fontFamily = Inter, fontSize = 16.sp, color = c.ink),
            cursorBrush = SolidColor(c.accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            modifier = Modifier
                .weight(1f)
                .semantics { contentDescription = searchDescription },
            decorationBox = { inner ->
                if (query.isEmpty()) Text(stringResource(R.string.files_search_placeholder), fontSize = 16.sp, color = c.muted)
                inner()
            },
        )
    }
}

@Composable
private fun FileRow(file: GokapiFile, first: Boolean, last: Boolean, onClick: () -> Unit) {
    val c = Gk.colors
    val shape = RoundedCornerShape(
        topStart = if (first) 16.dp else 0.dp,
        topEnd = if (first) 16.dp else 0.dp,
        bottomStart = if (last) 16.dp else 0.dp,
        bottomEnd = if (last) 16.dp else 0.dp,
    )
    val icon = remember(c.accent, c.fileIconFold) { GkIcons.fileFilled(c.accent, c.fileIconFold) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Image(icon, contentDescription = null, modifier = Modifier.size(22.dp))
            Text(
                file.name,
                modifier = Modifier.weight(1f),
                fontSize = 16.sp,
                color = c.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(GkIcons.Chevron, contentDescription = null, tint = c.chevron, modifier = Modifier.size(18.dp))
        }
        if (!last) HorizontalDivider(color = c.line, thickness = 1.dp)
    }
}
