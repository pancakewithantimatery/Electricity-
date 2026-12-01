package com.example.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.MonoTypography

data class ParameterHelpSpec(
    val fieldCode: String,
    @StringRes val titleRes: Int,
    @StringRes val descriptionRes: Int,
    @StringRes val ruleRes: Int
)

/**
 * Справочник контекстных подсказок по всем полям ввода ТЗ (FR-CALC-01: IN-01..IN-14).
 */
object ParameterHelpCatalog {
    private val specs: Map<String, ParameterHelpSpec> = listOf(
        ParameterHelpSpec("IN-01", R.string.help_in01_title, R.string.help_in01_desc, R.string.help_in01_rule),
        ParameterHelpSpec("IN-02", R.string.help_in02_title, R.string.help_in02_desc, R.string.help_in02_rule),
        ParameterHelpSpec("IN-03", R.string.help_in03_title, R.string.help_in03_desc, R.string.help_in03_rule),
        ParameterHelpSpec("IN-04a", R.string.help_in04a_title, R.string.help_in04a_desc, R.string.help_in04a_rule),
        ParameterHelpSpec("IN-04b", R.string.help_in04b_title, R.string.help_in04b_desc, R.string.help_in04b_rule),
        ParameterHelpSpec("IN-05", R.string.help_in05_title, R.string.help_in05_desc, R.string.help_in05_rule),
        ParameterHelpSpec("IN-06", R.string.help_in06_title, R.string.help_in06_desc, R.string.help_in06_rule),
        ParameterHelpSpec("IN-07", R.string.help_in07_title, R.string.help_in07_desc, R.string.help_in07_rule),
        ParameterHelpSpec("IN-08", R.string.help_in08_title, R.string.help_in08_desc, R.string.help_in08_rule),
        ParameterHelpSpec("IN-09", R.string.help_in09_title, R.string.help_in09_desc, R.string.help_in09_rule),
        ParameterHelpSpec("IN-10", R.string.help_in10_title, R.string.help_in10_desc, R.string.help_in10_rule),
        ParameterHelpSpec("IN-11", R.string.help_in11_title, R.string.help_in11_desc, R.string.help_in11_rule),
        ParameterHelpSpec("IN-12", R.string.help_in12_title, R.string.help_in12_desc, R.string.help_in12_rule),
        ParameterHelpSpec("IN-13", R.string.help_in13_title, R.string.help_in13_desc, R.string.help_in13_rule),
        ParameterHelpSpec("IN-14", R.string.help_in14_title, R.string.help_in14_desc, R.string.help_in14_rule)
    ).associateBy { it.fieldCode }

    fun forCode(fieldCode: String): ParameterHelpSpec? = specs[fieldCode]

    fun allCodes(): Set<String> = specs.keys
}

/**
 * Всплывающее окно контекстной справки по параметру (FR-CALC-01).
 */
@Composable
fun ParameterHelpDialog(
    spec: ParameterHelpSpec,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("help_dialog_${spec.fieldCode.lowercase()}"),
        icon = {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = spec.fieldCode,
                        style = MonoTypography.badge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = stringResource(spec.titleRes),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(spec.descriptionRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.help_rule_header),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Text(
                            text = stringResource(spec.ruleRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("help_dialog_close")
            ) {
                Text(stringResource(R.string.action_got_it))
            }
        }
    )
}
