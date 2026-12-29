package app.papertrail.reader.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RssFeed
import androidx.compose.material.icons.outlined.Schedule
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.papertrail.reader.R
import app.papertrail.reader.data.Article
import app.papertrail.reader.data.ArticleLocation
import app.papertrail.reader.data.SampleArticles
import app.papertrail.reader.ui.eink.EinkBlack
import app.papertrail.reader.ui.eink.EinkPopupMenu
import app.papertrail.reader.ui.eink.EinkWhite
import app.papertrail.reader.ui.eink.PapertrailTheme
import app.papertrail.reader.ui.eink.einkPressHighlight

@Composable
fun MainScreen(
  viewModel: MainViewModel,
  onLogout: () -> Unit = {},
  onArticleClick: (String) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  MainContent(
    uiState = uiState,
    onLocationSelected = viewModel::selectLocation,
    onRefresh = viewModel::refresh,
    onArticleClick = onArticleClick,
    onLogout = onLogout,
    modifier = modifier,
  )
}

@Composable
internal fun MainContent(
  uiState: MainUiState,
  onLocationSelected: (ArticleLocation) -> Unit,
  onRefresh: () -> Unit,
  onArticleClick: (String) -> Unit,
  onLogout: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Scaffold(
    modifier = modifier,
    bottomBar = {
      MainBottomBar(
        selectedLocation = uiState.selectedLocation,
        isRefreshing = uiState.isRefreshing,
        onLocationSelected = onLocationSelected,
        onRefresh = onRefresh,
        onLogout = onLogout,
      )
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    ) {
      if (uiState.isRefreshing) {
        Text(
          text = stringResource(R.string.refreshing),
          style = MaterialTheme.typography.bodyMedium,
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        )
      }
      when {
        uiState.isLoading -> ListMessage(stringResource(R.string.loading_articles))

        uiState.articles.isEmpty() -> ListMessage(stringResource(R.string.no_articles))

        else -> ArticleList(
          articles = uiState.articles,
          onArticleClick = onArticleClick,
        )
      }
    }
  }
}

@Composable
private fun MainBottomBar(
  selectedLocation: ArticleLocation,
  isRefreshing: Boolean,
  onLocationSelected: (ArticleLocation) -> Unit,
  onRefresh: () -> Unit,
  onLogout: () -> Unit,
) {
  var menuExpanded by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .background(EinkWhite),
  ) {
    HorizontalDivider(thickness = 1.dp, color = EinkBlack)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(start = 8.dp, top = 4.dp, end = 4.dp, bottom = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      AdaptiveLocationTabs(
        selectedLocation = selectedLocation,
        onLocationSelected = onLocationSelected,
        modifier = Modifier.weight(1f),
      )
      EinkIconButton(
        imageVector = Icons.Outlined.Refresh,
        contentDescription = stringResource(
          if (isRefreshing) R.string.refreshing else R.string.refresh,
        ),
        onClick = onRefresh,
        enabled = !isRefreshing,
        modifier = Modifier.size(48.dp),
      )
      Box {
        EinkIconButton(
          imageVector = Icons.Outlined.MoreVert,
          contentDescription = stringResource(R.string.more_actions),
          onClick = { menuExpanded = true },
          modifier = Modifier.size(48.dp),
        )
        EinkPopupMenu(
          expanded = menuExpanded,
          onDismissRequest = { menuExpanded = false },
        ) {
          DropdownMenuItem(
            text = { Text(text = stringResource(R.string.log_out)) },
            onClick = {
              menuExpanded = false
              onLogout()
            },
            modifier = Modifier.heightIn(min = 56.dp),
          )
        }
      }
    }
  }
}

// Four 112dp tabs plus three 2dp gaps, measured after the trailing actions.
private val fullLocationTabsMinWidth = 454.dp
private val selectionUnderlineGap = 4.dp
private val selectionUnderlineHeight = 2.dp
private val selectionUnderlineExtension = 1.dp

@Composable
private fun AdaptiveLocationTabs(
  selectedLocation: ArticleLocation,
  onLocationSelected: (ArticleLocation) -> Unit,
  modifier: Modifier = Modifier,
) {
  BoxWithConstraints(modifier = modifier) {
    if (maxWidth < fullLocationTabsMinWidth) {
      LocationDropdown(
        selectedLocation = selectedLocation,
        onLocationSelected = onLocationSelected,
        modifier = Modifier.fillMaxWidth(),
      )
    } else {
      LocationTabs(
        selectedLocation = selectedLocation,
        onLocationSelected = onLocationSelected,
        modifier = Modifier.fillMaxWidth(),
      )
    }
  }
}

@Composable
private fun LocationDropdown(
  selectedLocation: ArticleLocation,
  onLocationSelected: (ArticleLocation) -> Unit,
  modifier: Modifier = Modifier,
) {
  var expanded by remember { mutableStateOf(false) }

  Box(modifier = modifier) {
    LocationDropdownTrigger(
      location = selectedLocation,
      onClick = { expanded = true },
      modifier = Modifier.fillMaxWidth(),
    )
    EinkPopupMenu(
      expanded = expanded,
      onDismissRequest = { expanded = false },
    ) {
      ArticleLocation.entries.forEach { location ->
        LocationTab(
          icon = location.icon(),
          label = location.displayName(),
          selected = location == selectedLocation,
          onClick = {
            expanded = false
            onLocationSelected(location)
          },
          modifier = Modifier.defaultMinSize(minWidth = 160.dp),
        )
      }
    }
  }
}

@Composable
private fun LocationDropdownTrigger(
  location: ArticleLocation,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val contentColor = if (pressed) EinkWhite else EinkBlack

  Box(
    modifier = modifier
      .heightIn(min = 56.dp)
      .einkPressHighlight(pressed = pressed)
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        role = Role.Button,
        onClick = onClick,
      )
      .padding(horizontal = 8.dp, vertical = 4.dp),
    contentAlignment = Alignment.Center,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      LocationLabel(
        icon = location.icon(),
        label = location.displayName(),
        contentColor = contentColor,
        modifier = Modifier.weight(1f),
      )
      Icon(
        imageVector = Icons.Outlined.UnfoldMore,
        contentDescription = null,
        tint = contentColor,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

@Composable
private fun LocationTabs(
  selectedLocation: ArticleLocation,
  onLocationSelected: (ArticleLocation) -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    ArticleLocation.entries.forEach { location ->
      LocationTab(
        icon = location.icon(),
        label = location.displayName(),
        selected = location == selectedLocation,
        onClick = { onLocationSelected(location) },
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun LocationTab(
  icon: ImageVector,
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val contentColor = if (pressed) EinkWhite else EinkBlack

  Box(
    modifier = modifier
      .heightIn(min = 56.dp)
      .einkPressHighlight(pressed = pressed)
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        role = Role.Tab,
        onClick = onClick,
      )
      .semantics { this.selected = selected }
      .padding(horizontal = 2.dp, vertical = 4.dp),
    contentAlignment = Alignment.Center,
  ) {
    LocationLabel(
      icon = icon,
      label = label,
      contentColor = contentColor,
      selected = selected,
      showSelectionIndicator = true,
    )
  }
}

@Composable
private fun LocationLabel(
  icon: ImageVector,
  label: String,
  contentColor: Color,
  selected: Boolean = false,
  showSelectionIndicator: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val density = LocalDensity.current
  var textWidth by remember { mutableStateOf(0.dp) }

  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = contentColor,
      modifier = Modifier
        .size(20.dp)
        .offset(
          y = if (showSelectionIndicator) {
            -((selectionUnderlineGap + selectionUnderlineHeight) / 2)
          } else {
            0.dp
          },
        ),
    )
    Column(modifier = Modifier.padding(start = 4.dp)) {
      Text(
        text = label,
        color = contentColor,
        style = MaterialTheme.typography.labelLarge,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { result ->
          if (showSelectionIndicator) {
            textWidth = with(density) {
              (result.getLineRight(0) - result.getLineLeft(0)).toDp()
            }
          }
        },
      )
      if (showSelectionIndicator) {
        Box(
          modifier = Modifier
            .padding(top = selectionUnderlineGap)
            .width(textWidth + selectionUnderlineExtension * 2)
            .height(selectionUnderlineHeight)
            .offset(x = -selectionUnderlineExtension)
            .background(if (selected) contentColor else Color.Transparent),
        )
      }
    }
  }
}

@Composable
private fun EinkIconButton(
  imageVector: ImageVector,
  contentDescription: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val inverted = enabled && pressed

  Box(
    modifier = modifier
      .einkPressHighlight(pressed = pressed, enabled = enabled)
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        enabled = enabled,
        role = Role.Button,
        onClick = onClick,
      ),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = imageVector,
      contentDescription = contentDescription,
      tint = if (inverted) EinkWhite else EinkBlack,
      modifier = Modifier.size(24.dp),
    )
  }
}

@Composable
private fun ArticleList(articles: List<Article>, onArticleClick: (String) -> Unit) {
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(bottom = 16.dp),
  ) {
    itemsIndexed(items = articles, key = { _, article -> article.id }) { index, article ->
      ArticleRow(
        article = article,
        onClick = { onArticleClick(article.id) },
      )
      if (index < articles.lastIndex) {
        HorizontalDivider(
          modifier = Modifier.padding(horizontal = 16.dp),
          thickness = 1.dp,
          color = EinkBlack,
        )
      }
    }
  }
}

@Composable
private fun ArticleRow(article: Article, onClick: () -> Unit) {
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val contentColor = if (pressed) EinkWhite else EinkBlack

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 88.dp)
      .einkPressHighlight(pressed = pressed, shape = RectangleShape)
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        role = Role.Button,
        onClick = onClick,
      )
      .padding(horizontal = 16.dp, vertical = 16.dp),
    verticalArrangement = Arrangement.Center,
  ) {
    Text(
      text = article.title,
      color = contentColor,
      style = MaterialTheme.typography.titleLarge,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.fillMaxWidth(),
    )
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = 8.dp),
      verticalAlignment = Alignment.Bottom,
    ) {
      if (article.author.isNotBlank()) {
        Text(
          text = article.author,
          color = contentColor,
          style = MaterialTheme.typography.bodyLarge,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier
            .weight(1f)
            .padding(end = 16.dp),
        )
      } else {
        Spacer(modifier = Modifier.weight(1f))
      }
      Text(
        text = stringResource(R.string.reading_time, article.readingTimeMinutes),
        color = contentColor,
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.End,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun ListMessage(message: String) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .padding(32.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = message,
      style = MaterialTheme.typography.bodyLarge,
      textAlign = TextAlign.Center,
    )
  }
}

private fun ArticleLocation.icon(): ImageVector = when (this) {
  ArticleLocation.INBOX -> Icons.Outlined.Inbox
  ArticleLocation.LATER -> Icons.Outlined.Schedule
  ArticleLocation.ARCHIVE -> Icons.Outlined.Inventory2
  ArticleLocation.FEED -> Icons.Outlined.RssFeed
}

@Composable
private fun ArticleLocation.displayName(): String = stringResource(
  when (this) {
    ArticleLocation.INBOX -> R.string.inbox
    ArticleLocation.LATER -> R.string.later
    ArticleLocation.ARCHIVE -> R.string.archive
    ArticleLocation.FEED -> R.string.feed
  },
)

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun MainScreenPreview() {
  PapertrailTheme {
    MainContent(
      uiState = MainUiState(
        selectedLocation = ArticleLocation.INBOX,
        articles = SampleArticles.all.filter { it.location == ArticleLocation.INBOX },
        isLoading = false,
      ),
      onLocationSelected = {},
      onRefresh = {},
      onArticleClick = {},
      onLogout = {},
    )
  }
}
