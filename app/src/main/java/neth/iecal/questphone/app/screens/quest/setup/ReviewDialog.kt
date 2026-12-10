package neth.iecal.questphone.app.screens.quest.setup

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import nethical.questphone.data.ExcludeFromReviewDialog
import kotlin.reflect.KClass
import kotlin.reflect.full.findAnnotation
import kotlin.reflect.full.memberProperties
import kotlin.reflect.jvm.isAccessible

@Composable
fun ReviewDialog(
    items: List<Any>,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(18.dp),
        containerColor = colors.surface,
        title = {
            Text(
                text = "Review Quest",
                style = MaterialTheme.typography.titleLarge,
                color = colors.onSurface
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(items) { item ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = formatClassName(item::class.simpleName ?: "Details"),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.primary
                        )
                        HorizontalDivider(color = colors.outline.copy(alpha = 0.18f))
                        RenderObject(item)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onConfirm, shape = RoundedCornerShape(10.dp)) {
                Text("Save Quest")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

private fun formatClassName(name: String): String =
    name.replace(Regex("([a-z])([A-Z])"), "$1 $2")

private fun formatFieldName(name: String): String =
    name.replace('_', ' ')
        .replace(Regex("([a-z])([A-Z])"), "$1 $2")
        .replaceFirstChar { it.uppercase() }

@Composable
private fun RenderObject(item: Any, indentLevel: Int = 0) {
    val properties = item::class.memberProperties
    properties.forEach { prop ->
        if (prop.findAnnotation<ExcludeFromReviewDialog>() == null) {
            prop.isAccessible = true
            val value = prop.getter.call(item)
            RenderProperty(prop.name, value, indentLevel)
        }
    }
}

@Composable
private fun RenderProperty(key: String, value: Any?, indentLevel: Int = 0) {
    val indent = Modifier.padding(start = (indentLevel * 12).dp)
    val colors = MaterialTheme.colorScheme

    when {
        value == null -> {
            DataFieldRow(key = formatFieldName(key), value = "-", modifier = indent)
        }
        value is Set<*> -> {
            val summary = if (value.isEmpty()) "None" else value.joinToString(", ") { it.toString() }
            DataFieldRow(key = formatFieldName(key), value = summary, modifier = indent)
        }
        isDataClass(value::class) -> {
            Column(modifier = Modifier.fillMaxWidth().then(indent), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = formatFieldName(key),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface
                )
                RenderObject(value, indentLevel + 1)
            }
        }
        else -> {
            DataFieldRow(key = formatFieldName(key), value = value.toString(), modifier = indent)
        }
    }
}

private fun isDataClass(kClass: KClass<*>): Boolean = kClass.isData

@Composable
private fun DataFieldRow(
    key: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = key,
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.weight(0.45f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = colors.onSurface,
            modifier = Modifier.weight(0.55f),
            maxLines = 3
        )
    }
}