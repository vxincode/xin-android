package com.example.blogadmin.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** 选择图片来源：相册、拍照或媒体库。 */
@Composable
fun ImageSourceDialog(
    onAlbum: () -> Unit,
    onCamera: () -> Unit,
    onLibrary: () -> Unit,
    onDismiss: () -> Unit,
) {
    AppDialog(title = "添加图片", onDismiss = onDismiss) {
        TextButton(onClick = onAlbum, modifier = Modifier.fillMaxWidth()) { Text("从相册选择") }
        TextButton(onClick = onCamera, modifier = Modifier.fillMaxWidth()) { Text("拍照") }
        TextButton(onClick = onLibrary, modifier = Modifier.fillMaxWidth()) { Text("从媒体库选择") }
    }
}

/**
 * 先选日期再选时间，确认后回调 Instant（按设备本地时区解释）。
 * 用系统的日期与时间对话框，避免引入实验性的 Compose 选择器。
 */
@Composable
fun DateTimePicker(
    initial: Instant?,
    onConfirm: (Instant) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()

    LaunchedEffect(Unit) {
        val start = (initial ?: Instant.now()).atZone(zone).toLocalDateTime()
        DatePickerDialog(
            context,
            { _, year, month, day ->
                TimePickerDialog(
                    context,
                    { _, hour, minute ->
                        val picked = LocalDateTime.of(year, month + 1, day, hour, minute)
                        onConfirm(picked.atZone(zone).toInstant())
                    },
                    start.hour,
                    start.minute,
                    true,
                ).apply { setOnCancelListener { onDismiss() } }.show()
            },
            start.year,
            start.monthValue - 1,
            start.dayOfMonth,
        ).apply { setOnCancelListener { onDismiss() } }.show()
    }
}

/** 离开编辑器时的确认：内容会存为本地草稿。 */
@Composable
fun LeaveEditorDialog(onLeave: () -> Unit, onDismiss: () -> Unit) {
    AppDialog(
        title = "离开编辑器",
        onDismiss = onDismiss,
        confirmText = "离开",
        onConfirm = onLeave,
        dismissText = "继续编辑",
    ) {
        Text(text = "内容会存为本地草稿，下次可以接着写。")
    }
}

/** 列布局的小工具：给 ColumnScope 之外的地方用。 */
@Composable
fun DialogText(text: String) {
    Column {
        Text(text = text)
    }
}
