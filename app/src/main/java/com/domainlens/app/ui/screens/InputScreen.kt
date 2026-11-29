package com.domainlens.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import com.domainlens.app.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.domainlens.app.ui.components.Pill
import com.domainlens.app.util.DomainUtil
import com.domainlens.app.vm.UiState

/**
 * 输入页：多行文本，每行一个域名；支持整段粘贴（会自动拆分空格/逗号/换行）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InputScreen(
    state: UiState,
    onInputChange: (String) -> Unit,
    onPaste: () -> Unit,
    onStart: () -> Unit,
    onIntelOnly: () -> Unit,
    recent: List<String> = emptyList(),
    onPickRecent: (String) -> Unit = {},
    onOpenResults: () -> Unit,
    onOpenSettings: () -> Unit,
    onClear: () -> Unit
) {
    val count = remember(state.input) { DomainUtil.splitBatch(state.input).size }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("域名注册商 & 托管查询") },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "设置")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Text(
                text = "每行一个域名，也可直接粘贴 URL、空格或逗号分隔的批量列表",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = state.input,
                onValueChange = onInputChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                label = { Text("域名列表") },
                placeholder = {
                    Text("example.com\ncloudflare.com\nhttps://www.aliyun.com")
                },
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = onPaste) {
                    Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("粘贴")
                }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = onClear, enabled = state.input.isNotEmpty()) {
                    Text("清空")
                }
                Spacer(Modifier.weight(1f))
                Pill("$count 个待查")
            }

            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                enabled = !state.running && count > 0
            ) {
                if (state.running) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("查询中 ${state.completed}/${state.total}")
                } else {
                    Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("开始查询")
                }
            }

            if (recent.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "最近查询",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    recent.take(3).forEach { domain ->
                        FilterChip(
                            selected = false,
                            onClick = { onPickRecent(domain) },
                            label = { Text(domain, maxLines = 1) }
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onIntelOnly,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                enabled = !state.running
            ) {
                Text("只查威胁情报（跳过 WHOIS）")
            }

            Spacer(Modifier.height(2.dp))
            Text(
                text = "威胁情报查询会直接调用已配置的情报厂商与 AI 解读，不查询注册商信息。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (state.running) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (state.entries.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = onOpenResults) {
                    Text("查看上次结果（${state.entries.size} 条）")
                }
            }

            state.message?.let { message ->
                Spacer(Modifier.height(4.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}