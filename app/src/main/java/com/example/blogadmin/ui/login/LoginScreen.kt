package com.example.blogadmin.ui.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.blogadmin.BuildConfig
import com.example.blogadmin.ui.components.AppButton
import com.example.blogadmin.ui.components.AppTextField
import com.example.blogadmin.ui.components.ButtonSize
import com.example.blogadmin.ui.theme.MonoSmall
import com.example.blogadmin.ui.theme.palette

@Composable
fun LoginScreen(
    viewModel: LoginViewModel,
    onLoggedIn: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = palette

    LaunchedEffect(Unit) {
        viewModel.loggedIn.collect { onLoggedIn() }
    }

    Column(
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
    ) {
        Text(
            text = state.siteName.ifEmpty { "XIN" },
            style = MaterialTheme.typography.displaySmall,
            color = colors.foreground,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "后台 · ${BuildConfig.SITE_URL}",
            style = MonoSmall,
            color = colors.mutedForeground,
        )

        Spacer(Modifier.height(40.dp))

        AppTextField(
            value = state.username,
            onValueChange = viewModel::onUsernameChange,
            label = "用户名",
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(16.dp))
        AppTextField(
            value = state.password,
            onValueChange = viewModel::onPasswordChange,
            label = "密码",
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { viewModel.submit() }),
            modifier = Modifier.fillMaxWidth(),
        )

        if (state.error.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = state.error,
                style = MaterialTheme.typography.bodySmall,
                color = colors.destructive,
            )
        }

        Spacer(Modifier.height(24.dp))
        AppButton(
            onClick = viewModel::submit,
            text = if (state.retryAfter > 0) "请等待 ${state.retryAfter} 秒" else "登录",
            enabled = state.canSubmit,
            loading = state.loading,
            size = ButtonSize.Lg,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(16.dp))
        Text(
            text = "登录状态会长期保留，不需要每次打开都登录。",
            style = MaterialTheme.typography.bodySmall,
            color = colors.mutedForeground,
        )
    }
}
