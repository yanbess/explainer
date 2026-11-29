package com.explainer.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.explainer.app.data.Lang
import com.explainer.app.data.Provider
import com.explainer.app.i18n.LocalStrings

private val RowShape = RoundedCornerShape(14.dp)

/** One option row: a flag / title / subtitle, highlighted when selected. */
@Composable
fun OptionRow(title: String, subtitle: String?, leading: String?, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RowShape)
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer)
            .then(if (selected) Modifier.border(1.dp, ButtonBlue, RowShape) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            Text(leading, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
            if (!subtitle.isNullOrBlank()) Text(subtitle, color = Muted, style = MaterialTheme.typography.bodySmall)
        }
        if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = ButtonBlue)
    }
}

/** List of languages as option rows (inside a scrolling column). Names are shown in [uiLang] and in the language itself. */
@Composable
fun LanguageList(options: List<Lang>, selected: String, uiLang: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { lang ->
            val own = lang.nativeName
            val local = lang.name(uiLang)
            OptionRow(
                title = local,
                subtitle = own.takeIf { !it.equals(local, ignoreCase = true) },
                leading = lang.flag,
                selected = lang.code == selected,
                onClick = { onSelect(lang.code) },
            )
        }
    }
}

/** Compact language selector for the settings screen. */
@Composable
fun LanguageDropdown(options: List<Lang>, selected: String, uiLang: String, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val current = options.firstOrNull { it.code == selected }
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RowShape)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .clickable { open = true }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(current?.flag ?: "🌐", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.width(12.dp))
            Text(current?.name(uiLang) ?: selected, modifier = Modifier.weight(1f))
            Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = Muted)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { lang ->
                DropdownMenuItem(
                    text = {
                        Text(
                            "${lang.flag}  ${lang.name(uiLang)}",
                            fontWeight = if (lang.code == selected) FontWeight.Bold else FontWeight.Normal,
                        )
                    },
                    onClick = { onSelect(lang.code); open = false },
                )
            }
        }
    }
}

/** AI provider choice + API key + model. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProviderSection(
    provider: Provider,
    key: String,
    model: String,
    onProvider: (Provider) -> Unit,
    onKey: (String) -> Unit,
    onModel: (String) -> Unit,
) {
    val s = LocalStrings.current
    var showKey by remember { mutableStateOf(false) }

    Text(s.aiProvider, style = MaterialTheme.typography.titleSmall)
    Spacer(Modifier.height(8.dp))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Provider.entries.forEach { p ->
            OptionRow(p.title, p.defaultModel, leading = null, selected = p == provider, onClick = { onProvider(p) })
        }
    }

    Spacer(Modifier.height(20.dp))
    Text(s.apiKey(provider.brand), style = MaterialTheme.typography.titleSmall)
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(
        value = key,
        onValueChange = onKey,
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text(provider.keyHint) },
        singleLine = true,
        shape = RowShape,
        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = { showKey = !showKey }) {
                Icon(
                    if (showKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = if (showKey) s.hideKey else s.showKey,
                )
            }
        },
    )
    Spacer(Modifier.height(6.dp))
    Text(s.getKey(provider.keyUrl), color = ButtonBlue, style = MaterialTheme.typography.bodySmall)
    Text(s.keyStored(provider.host), color = Muted, style = MaterialTheme.typography.bodySmall)

    Spacer(Modifier.height(20.dp))
    Text(s.model, style = MaterialTheme.typography.titleSmall)
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(
        value = model,
        onValueChange = onModel,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        shape = RowShape,
    )
    Spacer(Modifier.height(8.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        provider.models.forEach { m ->
            FilterChip(selected = model == m, onClick = { onModel(m) }, label = { Text(m) })
        }
    }
    Text(s.modelHint(provider.defaultModel), color = Muted, style = MaterialTheme.typography.bodySmall)
}
