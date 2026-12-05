package dev.tornax.gokapi.ui.login

import androidx.compose.ui.res.stringResource
import dev.tornax.gokapi.R
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.tornax.gokapi.ui.components.ErrorCard
import dev.tornax.gokapi.ui.components.GkTextField
import dev.tornax.gokapi.ui.components.PillButton
import dev.tornax.gokapi.ui.containerViewModel
import dev.tornax.gokapi.ui.theme.GkIcons
import dev.tornax.gokapi.ui.theme.Gk

@Composable
fun LoginScreen(onLoggedIn: () -> Unit) {
    val vm = containerViewModel { LoginViewModel(it) }
    val c = Gk.colors
    val scroll = rememberScrollState()

    LaunchedEffect(vm.error) {
        if (vm.error != null) scroll.animateScrollTo(scroll.maxValue)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .systemBarsPadding()
            .imePadding(),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scroll)
                .padding(start = 24.dp, end = 24.dp, top = 96.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(40.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(c.accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(GkIcons.CloudUpload, contentDescription = null, tint = Color.White, modifier = Modifier.size(36.dp))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.app_name), fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.56).sp, color = c.ink)
                    Text(stringResource(R.string.login_subtitle), fontSize = 15.sp, color = c.muted)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                GkTextField(
                    value = vm.serverUrl,
                    onValueChange = { vm.serverUrl = it },
                    label = stringResource(R.string.login_server_label),
                    placeholder = stringResource(R.string.login_server_placeholder),
                    keyboardType = KeyboardType.Uri,
                    isError = vm.errorField == LoginField.SERVER,
                )
                GkTextField(
                    value = vm.token,
                    onValueChange = { vm.token = it },
                    label = stringResource(R.string.login_token_label),
                    placeholder = stringResource(R.string.login_token_placeholder),
                    helper = stringResource(R.string.login_token_helper),
                    isPassword = true,
                    revealable = true,
                    isError = vm.errorField == LoginField.TOKEN,
                    keyboardActions = KeyboardActions(onDone = { vm.login(onLoggedIn) }),
                )
            }

            vm.error?.let { ErrorCard(it, onClear = vm::clearError) }
        }

        PillButton(
            text = stringResource(R.string.login_button),
            onClick = { vm.login(onLoggedIn) },
            loading = vm.loading,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
        )
        Spacer(Modifier.size(0.dp))
    }
}
