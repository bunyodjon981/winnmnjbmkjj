package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.FilterRuleEntity
import com.example.domain.AdDomainCatalog
import com.example.ui.DomainTestResult
import com.example.ui.MainUiState
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalShieldColors

@Composable
fun RulesScreen(
    uiState: MainUiState,
    onAddRule: (domain: String, isAllowlist: Boolean) -> Unit,
    onDeleteRule: (id: Long) -> Unit,
    onTestDomain: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val shieldColors = LocalShieldColors.current
    var showAllowlist by remember { mutableStateOf(false) }
    var domainInput by remember { mutableStateOf("") }
    var testInput by remember { mutableStateOf("") }

    val activeRules = remember(uiState.rules, showAllowlist) {
        uiState.rules.filter { it.isAllowlist == showAllowlist }
    }

    val sampleDomains = remember {
        listOf(
            "doubleclick.net",
            "ads.yandex.ru",
            "unityads.unity3d.com",
            "pagead2.googlesyndication.com",
            "wikipedia.org"
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.rules_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // Built-in Engine Coverage Banner
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(30.dp)
                    )
                    Column {
                        Text(
                            text = "${AdDomainCatalog.totalBuiltInDomainsCount()}+ o‘rnatilgan reklama bazasi faol",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Google AdMob, Yandex Ads, Unity, AppLovin, Pop-up va Trekerlar avtomatik aniqlanadi.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Live Domain Tester Card
        item {
            DomainTesterCard(
                testInput = testInput,
                onTestInputChange = { testInput = it },
                sampleDomains = sampleDomains,
                testResult = uiState.testResult,
                onRunTest = { onTestDomain(testInput) },
                onPickSample = { sample ->
                    testInput = sample
                    onTestDomain(sample)
                }
            )
        }

        // Blocklist vs Allowlist Segmented Control
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = !showAllowlist,
                    onClick = { showAllowlist = false },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("rules_tab_blocklist")
                ) {
                    Text(stringResource(R.string.rules_tab_block))
                }
                SegmentedButton(
                    selected = showAllowlist,
                    onClick = { showAllowlist = true },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("rules_tab_allowlist")
                ) {
                    Text(stringResource(R.string.rules_tab_allow))
                }
            }
        }

        // Add Custom Domain Form
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = domainInput,
                    onValueChange = { domainInput = it },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("rule_domain_input"),
                    placeholder = { Text(stringResource(R.string.rules_add_hint)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium
                )
                Button(
                    onClick = {
                        if (domainInput.isNotBlank()) {
                            onAddRule(domainInput, showAllowlist)
                            domainInput = ""
                        }
                    },
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("add_rule_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(imageVector = Icons.Rounded.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.rules_add_btn))
                }
            }
        }

        if (activeRules.isEmpty()) {
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, shieldColors.cardBorder)
                ) {
                    Text(
                        text = if (showAllowlist) {
                            stringResource(R.string.rules_empty_allow)
                        } else {
                            stringResource(R.string.rules_empty_block)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(activeRules, key = { it.id }) { rule ->
                RuleRowCard(rule = rule, onDelete = { onDeleteRule(rule.id) })
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun DomainTesterCard(
    testInput: String,
    onTestInputChange: (String) -> Unit,
    sampleDomains: List<String>,
    testResult: DomainTestResult?,
    onRunTest: () -> Unit,
    onPickSample: (String) -> Unit
) {
    val shieldColors = LocalShieldColors.current
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, shieldColors.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Science,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = stringResource(R.string.rules_tester_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = stringResource(R.string.rules_tester_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(sampleDomains) { sample ->
                    SuggestionChip(
                        onClick = { onPickSample(sample) },
                        label = {
                            Text(
                                text = sample,
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = testInput,
                    onValueChange = onTestInputChange,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("test_domain_input"),
                    placeholder = { Text(stringResource(R.string.rules_tester_hint)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium
                )
                Button(
                    onClick = onRunTest,
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("test_domain_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Text(stringResource(R.string.rules_tester_btn))
                }
            }

            AnimatedVisibility(visible = testResult != null) {
                testResult?.let { result ->
                    val accent = if (result.isBlocked) shieldColors.blocked else shieldColors.active
                    val bg = if (result.isBlocked) {
                        shieldColors.blockedContainer.copy(alpha = 0.65f)
                    } else {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(bg)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (result.isBlocked) Icons.Rounded.Block else Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = accent
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (result.isBlocked) {
                                    "BLOKLANDI • ${result.categoryLabel ?: ""}"
                                } else {
                                    "RUXSAT BERILDI"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                            Text(
                                text = "${result.input} — ${result.reason}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RuleRowCard(
    rule: FilterRuleEntity,
    onDelete: () -> Unit
) {
    val shieldColors = LocalShieldColors.current
    val accent = if (rule.isAllowlist) shieldColors.active else shieldColors.blocked

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, shieldColors.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (rule.isAllowlist) Icons.Rounded.CheckCircle else Icons.Rounded.Block,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = rule.domain,
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = rule.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "Qoidani o‘chirish",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
