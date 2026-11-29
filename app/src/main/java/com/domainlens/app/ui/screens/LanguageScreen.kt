package com.domainlens.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.domainlens.app.ui.i18n.AppLanguage

/**
 * 首次启动的语言选择页：必须选一次才进入主界面。
 * 之后可以在「关于」页或设置页切换，不需要重装。
 */
@Composable
fun LanguageScreen(
    firstRun: Boolean,
    current: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
    onCancel: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (firstRun) "选择界面语言" else "界面语言",
            style = MaterialTheme.typography.headlineSmall
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Choose your language · 选择语言",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(28.dp))

        Button(
            onClick = { onSelect(AppLanguage.ZH) },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Text("简体中文")
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = { onSelect(AppLanguage.EN) },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Text("English")
        }

        Spacer(Modifier.height(24.dp))
        Text(
            text = "只影响应用内文案，不改变系统语言。可在「设置 → 关于」再次切换。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (!firstRun && onCancel != null) {
            Spacer(Modifier.height(16.dp))
            OutlinedButton(onClick = onCancel) { Text("取消") }
        }
    }
}
