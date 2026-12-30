package app.papertrail.reader.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.papertrail.reader.R
import app.papertrail.reader.settings.AppSettings
import app.papertrail.reader.settings.BinaryPrefetchLocation
import app.papertrail.reader.settings.FeedPrefetch
import app.papertrail.reader.settings.PrefetchSettings
import app.papertrail.reader.ui.eink.EinkBlack
import app.papertrail.reader.ui.eink.EinkButton
import app.papertrail.reader.ui.eink.EinkExpansionCategorySwitch
import app.papertrail.reader.ui.eink.EinkExpansionPanel
import app.papertrail.reader.ui.eink.EinkNavigationPanel
import app.papertrail.reader.ui.eink.EinkPopupMenu
import app.papertrail.reader.ui.eink.EinkSegmentedOption
import app.papertrail.reader.ui.eink.EinkSingleChoiceSegmentedButton
import app.papertrail.reader.ui.eink.EinkSwitch
import app.papertrail.reader.ui.eink.EinkWhite
import app.papertrail.reader.ui.eink.PapertrailTheme
import app.papertrail.reader.ui.eink.einkPressHighlight

internal enum class SettingsSection {
  VIEW,
  PREFETCH,
}

@Composable
fun SettingsScreen(
  viewModel: SettingsViewModel,
  onBack: () -> Unit,
  onAbout: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val settings by viewModel.settings.collectAsStateWithLifecycle()
  SettingsContent(
    settings = settings,
    onBack = onBack,
    onAbout = onAbout,
    onUnreadOnlyFeedChange = viewModel::setUnreadOnlyFeed,
    onPrefetchEnabledChange = viewModel::setPrefetchEnabled,
    onLocationPrefetchEnabledChange = viewModel::setLocationPrefetchEnabled,
    onFeedPrefetchChange = viewModel::setFeedPrefetch,
    modifier = modifier,
  )
}

@Composable
internal fun SettingsContent(
  settings: AppSettings?,
  onBack: () -> Unit,
  onAbout: () -> Unit,
  onUnreadOnlyFeedChange: (Boolean) -> Unit,
  onPrefetchEnabledChange: (Boolean) -> Unit,
  onLocationPrefetchEnabledChange: (BinaryPrefetchLocation, Boolean) -> Unit,
  onFeedPrefetchChange: (FeedPrefetch) -> Unit,
  modifier: Modifier = Modifier,
  initialExpandedSection: SettingsSection? = SettingsSection.VIEW,
) {
  var expandedSection by rememberSaveable(initialExpandedSection) {
    mutableStateOf(initialExpandedSection)
  }

  Scaffold(
    modifier = modifier,
    topBar = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .background(EinkWhite)
          .statusBarsPadding(),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          EinkButton(
            onClick = onBack,
            icon = Icons.AutoMirrored.Outlined.ArrowBack,
            iconContentDescription = stringResource(R.string.back),
          )
          Text(
            text = stringResource(R.string.settings),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(start = 16.dp),
          )
        }
        HorizontalDivider(thickness = 1.dp, color = EinkBlack)
      }
    },
  ) { innerPadding ->
    if (settings == null) {
      Box(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = stringResource(R.string.loading_settings),
          style = MaterialTheme.typography.bodyLarge,
        )
      }
    } else {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 24.dp, vertical = 8.dp),
      ) {
        EinkExpansionPanel(
          title = stringResource(R.string.settings_view),
          expanded = expandedSection == SettingsSection.VIEW,
          onExpandedChange = { expanded ->
            expandedSection = if (expanded) SettingsSection.VIEW else null
          },
        ) {
          SettingsSwitchRow(
            label = stringResource(R.string.settings_unread_only),
            checked = settings.unreadOnlyFeed,
            onCheckedChange = onUnreadOnlyFeedChange,
          )
          Spacer(modifier = Modifier.height(8.dp))
        }

        Spacer(modifier = Modifier.height(16.dp))

        EinkExpansionPanel(
          title = stringResource(R.string.settings_prefetch_articles),
          expanded = expandedSection == SettingsSection.PREFETCH,
          onExpandedChange = { expanded ->
            expandedSection = if (expanded) SettingsSection.PREFETCH else null
          },
          categorySwitch = EinkExpansionCategorySwitch(
            checked = settings.prefetch.enabled,
            contentDescription = stringResource(R.string.settings_prefetch_enabled),
            onCheckedChange = onPrefetchEnabledChange,
          ),
        ) {
          SettingsSwitchRow(
            label = stringResource(R.string.inbox),
            checked = settings.prefetch.inbox,
            enabled = settings.prefetch.enabled,
            indented = true,
            onCheckedChange = { enabled ->
              onLocationPrefetchEnabledChange(BinaryPrefetchLocation.INBOX, enabled)
            },
          )
          HorizontalDivider(
            thickness = 1.dp,
            color = EinkBlack,
            modifier = Modifier.padding(horizontal = 16.dp),
          )
          SettingsSwitchRow(
            label = stringResource(R.string.later),
            checked = settings.prefetch.later,
            enabled = settings.prefetch.enabled,
            indented = true,
            onCheckedChange = { enabled ->
              onLocationPrefetchEnabledChange(BinaryPrefetchLocation.LATER, enabled)
            },
          )
          HorizontalDivider(
            thickness = 1.dp,
            color = EinkBlack,
            modifier = Modifier.padding(horizontal = 16.dp),
          )
          SettingsSwitchRow(
            label = stringResource(R.string.archive),
            checked = settings.prefetch.archive,
            enabled = settings.prefetch.enabled,
            indented = true,
            onCheckedChange = { enabled ->
              onLocationPrefetchEnabledChange(BinaryPrefetchLocation.ARCHIVE, enabled)
            },
          )
          HorizontalDivider(
            thickness = 1.dp,
            color = EinkBlack,
            modifier = Modifier.padding(horizontal = 16.dp),
          )
          FeedPrefetchRow(
            selected = settings.prefetch.feed,
            enabled = settings.prefetch.enabled,
            onSelected = onFeedPrefetchChange,
            modifier = Modifier.padding(start = 32.dp, top = 8.dp, end = 16.dp),
          )
          Spacer(modifier = Modifier.height(8.dp))
        }

        Spacer(modifier = Modifier.height(16.dp))

        EinkNavigationPanel(
          title = stringResource(R.string.about),
          onClick = onAbout,
        )
      }
    }
  }
}

@Composable
private fun SettingsSwitchRow(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  indented: Boolean = false,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val highlighted = enabled && pressed
  val contentColor = if (highlighted) EinkWhite else EinkBlack

  Row(
    modifier = modifier
      .fillMaxWidth()
      .heightIn(min = 56.dp)
      .einkPressHighlight(pressed = pressed, enabled = enabled)
      .toggleable(
        value = checked,
        interactionSource = interactionSource,
        indication = null,
        enabled = enabled,
        role = Role.Switch,
        onValueChange = onCheckedChange,
      )
      .padding(
        start = if (indented) 32.dp else 16.dp,
        top = 8.dp,
        end = 16.dp,
        bottom = 8.dp,
      ),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      color = contentColor,
      style = MaterialTheme.typography.bodyLarge,
      modifier = Modifier.weight(1f),
    )
    EinkSwitch(
      checked = checked,
      contentColor = contentColor,
      pressed = highlighted,
      enabled = enabled,
      modifier = Modifier.padding(start = 16.dp),
    )
  }
}

@Composable
private fun FeedPrefetchRow(
  selected: FeedPrefetch,
  enabled: Boolean,
  onSelected: (FeedPrefetch) -> Unit,
  modifier: Modifier = Modifier,
) {
  val options = FeedPrefetch.entries.map { prefetch ->
    EinkSegmentedOption(value = prefetch, label = prefetch.label())
  }
  EinkSingleChoiceSegmentedButton(
    options = options,
    selected = selected,
    onSelected = onSelected,
    fallback = {
      FeedPrefetchMenuTrigger(
        selected = selected,
        enabled = enabled,
        onSelected = onSelected,
      )
    },
    modifier = modifier,
    enabled = enabled,
    label = stringResource(R.string.feed),
  )
}

@Composable
private fun FeedPrefetchMenuTrigger(
  selected: FeedPrefetch,
  enabled: Boolean,
  onSelected: (FeedPrefetch) -> Unit,
  modifier: Modifier = Modifier,
) {
  var expanded by remember { mutableStateOf(false) }
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val highlighted = enabled && pressed
  val contentColor = if (highlighted) EinkWhite else EinkBlack

  Box(modifier = modifier) {
    Row(
      modifier = Modifier
        .defaultMinSize(minWidth = 120.dp, minHeight = 48.dp)
        .einkPressHighlight(pressed = pressed, enabled = enabled)
        .clickable(
          interactionSource = interactionSource,
          indication = null,
          enabled = enabled,
          role = Role.Button,
          onClick = { expanded = true },
        )
        .padding(horizontal = 12.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = selected.label(),
        color = contentColor,
        style = MaterialTheme.typography.bodyLarge,
      )
      Icon(
        imageVector = Icons.Outlined.UnfoldMore,
        contentDescription = null,
        tint = contentColor,
        modifier = Modifier.padding(start = 8.dp).size(24.dp),
      )
    }
    EinkPopupMenu(
      expanded = expanded,
      onDismissRequest = { expanded = false },
    ) {
      FeedPrefetch.entries.forEach { prefetch ->
        val isSelected = prefetch == selected
        DropdownMenuItem(
          text = {
            SelectionLabel(
              text = prefetch.label(),
              selected = isSelected,
            )
          },
          onClick = {
            expanded = false
            onSelected(prefetch)
          },
          modifier = Modifier
            .defaultMinSize(minWidth = 240.dp)
            .heightIn(min = 56.dp)
            .semantics { this[SemanticsProperties.Selected] = isSelected },
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        )
      }
    }
  }
}

@Composable
private fun SelectionLabel(text: String, selected: Boolean) {
  Column(modifier = Modifier.width(IntrinsicSize.Min)) {
    Text(
      text = text,
      style = MaterialTheme.typography.bodyLarge,
      modifier = Modifier.padding(horizontal = 1.dp),
    )
    Spacer(modifier = Modifier.height(4.dp))
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(2.dp)
        .background(if (selected) EinkBlack else EinkWhite),
    )
  }
}

@Composable
private fun FeedPrefetch.label(): String = stringResource(
  when (this) {
    FeedPrefetch.NONE -> R.string.settings_prefetch_none
    FeedPrefetch.UNREAD -> R.string.settings_prefetch_unread
    FeedPrefetch.ALL -> R.string.settings_prefetch_all
  },
)

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun SettingsScreenPreview() {
  PapertrailTheme {
    SettingsContent(
      settings = AppSettings(),
      onBack = {},
      onAbout = {},
      onUnreadOnlyFeedChange = {},
      onPrefetchEnabledChange = {},
      onLocationPrefetchEnabledChange = { _, _ -> },
      onFeedPrefetchChange = {},
    )
  }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun SettingsScreenDisabledPreview() {
  PapertrailTheme {
    SettingsContent(
      settings = AppSettings(prefetch = PrefetchSettings(enabled = false)),
      onBack = {},
      onAbout = {},
      onUnreadOnlyFeedChange = {},
      onPrefetchEnabledChange = {},
      onLocationPrefetchEnabledChange = { _, _ -> },
      onFeedPrefetchChange = {},
      initialExpandedSection = SettingsSection.PREFETCH,
    )
  }
}
