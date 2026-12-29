package app.papertrail.reader.ui.main

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import app.papertrail.reader.R
import app.papertrail.reader.data.Article
import app.papertrail.reader.data.ArticleLocation
import app.papertrail.reader.data.SampleArticles
import app.papertrail.reader.ui.eink.EinkBlack
import app.papertrail.reader.ui.eink.EinkPopupMenu
import app.papertrail.reader.ui.eink.EinkToast
import app.papertrail.reader.ui.eink.EinkWhite
import app.papertrail.reader.ui.eink.PapertrailTheme
import app.papertrail.reader.ui.eink.einkPressHighlight
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.flowOf

@Composable
fun MainScreen(
  viewModel: MainViewModel,
  onAccountClick: () -> Unit = {},
  accountEmail: String? = null,
  onArticleClick: (String) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
  val articles = viewModel.articles.collectAsLazyPagingItems()
  MainContent(
    uiState = uiState,
    toastMessage = toastMessage,
    articles = articles,
    onLocationSelected = viewModel::selectLocation,
    onShowViewedFeedItemsChange = viewModel::setShowViewedFeedItems,
    onRefresh = viewModel::refresh,
    onArticleClick = onArticleClick,
    onAccountClick = onAccountClick,
    accountEmail = accountEmail,
    modifier = modifier,
  )
}

@Composable
internal fun MainContent(
  uiState: MainUiState,
  toastMessage: MainToastMessage?,
  articles: LazyPagingItems<Article>,
  onLocationSelected: (ArticleLocation) -> Unit,
  onShowViewedFeedItemsChange: (Boolean) -> Unit,
  onRefresh: () -> Unit,
  onArticleClick: (String) -> Unit,
  onAccountClick: () -> Unit,
  accountEmail: String? = null,
  modifier: Modifier = Modifier,
) {
  Scaffold(
    modifier = modifier,
    bottomBar = {
      MainBottomBar(
        selectedLocation = uiState.selectedLocation,
        showViewedFeedItems = uiState.showViewedFeedItems,
        isRefreshing = uiState.isRefreshing,
        onLocationSelected = onLocationSelected,
        onShowViewedFeedItemsChange = onShowViewedFeedItemsChange,
        onRefresh = onRefresh,
        onAccountClick = onAccountClick,
        accountEmail = accountEmail,
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        if (uiState.refreshFailed) {
          Text(
            text = stringResource(R.string.refresh_error),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 8.dp),
          )
        }
        if (uiState.isRefreshing) {
          Text(
            text = stringResource(R.string.refreshing),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 8.dp),
          )
        }
        val refreshState = articles.loadState.refresh
        when {
          refreshState is LoadState.Loading && articles.itemCount == 0 ->
            ListMessage(stringResource(R.string.loading_articles))

          refreshState is LoadState.Error && articles.itemCount == 0 ->
            ListErrorMessage(onRetry = articles::retry)

          articles.itemCount == 0 -> ListMessage(stringResource(R.string.no_articles))

          else -> {
            if (refreshState is LoadState.Error) {
              PagingErrorRow(onRetry = articles::retry)
            }
            ArticleList(
              articles = articles,
              onArticleClick = onArticleClick,
            )
          }
        }
      }
      toastMessage?.let { message ->
        key(message.id) {
          EinkToast(
            text = stringResource(
              when (message.type) {
                MainToastType.REFRESH_COMPLETE -> R.string.refresh_complete
                MainToastType.REFRESH_FAILED -> R.string.refresh_failed
              },
            ),
            modifier = Modifier
              .align(Alignment.BottomCenter)
              .padding(horizontal = 16.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun UnreadOnlyMenuItem(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val contentColor = if (pressed) EinkWhite else EinkBlack

  Row(
    modifier = Modifier
      .defaultMinSize(minWidth = 240.dp)
      .fillMaxWidth()
      .heightIn(min = 56.dp)
      .einkPressHighlight(pressed = pressed)
      .toggleable(
        value = checked,
        interactionSource = interactionSource,
        indication = null,
        role = Role.Switch,
        onValueChange = onCheckedChange,
      )
      .padding(horizontal = 16.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = stringResource(R.string.unread_only),
      color = contentColor,
      style = MaterialTheme.typography.bodyLarge,
      modifier = Modifier.weight(1f),
    )
    EinkSwitch(
      checked = checked,
      contentColor = contentColor,
      pressed = pressed,
      modifier = Modifier.padding(start = 16.dp),
    )
  }
}

/** A binary switch with immediate state changes and no animation (ADR-0012). */
@Composable
private fun EinkSwitch(
  checked: Boolean,
  contentColor: Color,
  pressed: Boolean,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier.size(width = 44.dp, height = 26.dp)) {
    val trackColor = if (pressed) EinkBlack else EinkWhite
    val strokeWidth = 2.dp.toPx()
    val thumbRadius = 9.dp.toPx()
    val thumbInset = 4.dp.toPx()
    val cornerRadius = CornerRadius(size.height / 2)
    val centerY = size.height / 2
    val centerX = if (checked) {
      size.width - thumbInset - thumbRadius
    } else {
      thumbInset + thumbRadius
    }

    drawRoundRect(
      color = trackColor,
      topLeft = Offset.Zero,
      size = size,
      cornerRadius = cornerRadius,
    )
    drawRoundRect(
      color = contentColor,
      topLeft = Offset(strokeWidth / 2, strokeWidth / 2),
      size = Size(
        width = size.width - strokeWidth,
        height = size.height - strokeWidth,
      ),
      cornerRadius = cornerRadius,
      style = Stroke(width = strokeWidth),
    )
    drawCircle(
      color = if (checked) contentColor else trackColor,
      radius = thumbRadius,
      center = Offset(centerX, centerY),
    )
    if (!checked) {
      drawCircle(
        color = contentColor,
        radius = thumbRadius - strokeWidth / 2,
        center = Offset(centerX, centerY),
        style = Stroke(width = strokeWidth),
      )
    }
  }
}

@Composable
private fun MainBottomBar(
  selectedLocation: ArticleLocation,
  showViewedFeedItems: Boolean,
  isRefreshing: Boolean,
  onLocationSelected: (ArticleLocation) -> Unit,
  onShowViewedFeedItemsChange: (Boolean) -> Unit,
  onRefresh: () -> Unit,
  onAccountClick: () -> Unit,
  accountEmail: String?,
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
          if (selectedLocation == ArticleLocation.FEED) {
            UnreadOnlyMenuItem(
              checked = !showViewedFeedItems,
              onCheckedChange = { unreadOnly ->
                onShowViewedFeedItemsChange(!unreadOnly)
              },
            )
          }
          DropdownMenuItem(
            text = {
              Text(
                text = stringResource(
                  if (isRefreshing) R.string.refreshing else R.string.refresh,
                ),
                style = MaterialTheme.typography.bodyLarge,
              )
            },
            onClick = {
              menuExpanded = false
              onRefresh()
            },
            enabled = !isRefreshing,
            modifier = Modifier
              .defaultMinSize(minWidth = 240.dp)
              .heightIn(min = 56.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
          )
          HorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp),
            thickness = 1.dp,
            color = EinkBlack,
          )
          DropdownMenuItem(
            text = {
              Column {
                Text(
                  text = stringResource(R.string.account),
                  style = MaterialTheme.typography.bodyLarge,
                  fontWeight = FontWeight.Bold,
                )
                accountEmail?.takeIf { it.isNotBlank() }?.let { email ->
                  Text(
                    text = email,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            },
            onClick = {
              menuExpanded = false
              onAccountClick()
            },
            modifier = Modifier
              .defaultMinSize(minWidth = 240.dp)
              .heightIn(min = 56.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
          )
        }
      }
    }
  }
}

// Minimum width for four 112dp tabs plus three 2dp gaps.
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
      IconLabel(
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
    IconLabel(
      icon = icon,
      label = label,
      contentColor = contentColor,
      selected = selected,
      showSelectionIndicator = true,
    )
  }
}

@Composable
private fun IconLabel(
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
private fun ArticleList(articles: LazyPagingItems<Article>, onArticleClick: (String) -> Unit) {
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(bottom = 16.dp),
  ) {
    items(
      count = articles.itemCount,
      key = articles.itemKey { article -> article.id },
    ) { index ->
      articles[index]?.let { article ->
        ArticleRow(
          article = article,
          onClick = { onArticleClick(article.id) },
        )
      }
      if (index < articles.itemCount - 1) {
        HorizontalDivider(
          modifier = Modifier.padding(horizontal = 16.dp),
          thickness = 1.dp,
          color = EinkBlack,
        )
      }
    }
    if (articles.loadState.append is LoadState.Loading) {
      item {
        Text(
          text = stringResource(R.string.loading_articles),
          style = MaterialTheme.typography.bodyLarge,
          textAlign = TextAlign.Center,
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        )
      }
    }
    if (articles.loadState.append is LoadState.Error) {
      item {
        PagingErrorRow(onRetry = articles::retry)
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
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.Top,
    ) {
      Text(
        text = article.title,
        color = contentColor,
        style = MaterialTheme.typography.titleLarge,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      ReadingProgressIndicator(
        progress = article.readingProgress ?: 0.0,
        contentColor = contentColor,
        modifier = Modifier.padding(start = 8.dp, top = 2.dp),
      )
    }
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
private fun ReadingProgressIndicator(
  progress: Double,
  contentColor: Color,
  modifier: Modifier = Modifier,
) {
  val normalizedProgress = progress.coerceIn(0.0, 1.0)
  Icon(
    painter = painterResource(clockLoaderIcon(normalizedProgress)),
    contentDescription = stringResource(
      R.string.reading_progress,
      (normalizedProgress * 100).roundToInt(),
    ),
    tint = contentColor,
    modifier = modifier.size(24.dp),
  )
}

internal fun clockLoaderIcon(progress: Double): Int {
  val normalizedProgress = progress.coerceIn(0.0, 1.0)
  return when {
    normalizedProgress <= 0.0 -> R.drawable.clock_loader_0
    normalizedProgress < 0.15 -> R.drawable.clock_loader_10
    normalizedProgress < 0.30 -> R.drawable.clock_loader_20
    normalizedProgress < 0.50 -> R.drawable.clock_loader_40
    normalizedProgress < 0.70 -> R.drawable.clock_loader_60
    normalizedProgress < 0.85 -> R.drawable.clock_loader_80
    normalizedProgress < 0.95 -> R.drawable.clock_loader_90
    else -> R.drawable.clock_loader_100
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

@Composable
private fun ListErrorMessage(onRetry: () -> Unit) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .padding(32.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text(
        text = stringResource(R.string.article_list_error),
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center,
      )
      EinkIconButton(
        imageVector = Icons.Outlined.Refresh,
        contentDescription = stringResource(R.string.retry),
        onClick = onRetry,
        modifier = Modifier
          .padding(top = 16.dp)
          .size(56.dp),
      )
    }
  }
}

@Composable
private fun PagingErrorRow(onRetry: () -> Unit) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = stringResource(R.string.article_list_error),
      style = MaterialTheme.typography.bodyLarge,
      modifier = Modifier.weight(1f),
    )
    EinkIconButton(
      imageVector = Icons.Outlined.Refresh,
      contentDescription = stringResource(R.string.retry),
      onClick = onRetry,
      modifier = Modifier.size(56.dp),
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
  val articles = remember {
    flowOf(
      PagingData.from(SampleArticles.all.filter { it.location == ArticleLocation.INBOX }),
    )
  }.collectAsLazyPagingItems()
  PapertrailTheme {
    MainContent(
      uiState = MainUiState(selectedLocation = ArticleLocation.INBOX),
      toastMessage = null,
      articles = articles,
      onLocationSelected = {},
      onShowViewedFeedItemsChange = {},
      onRefresh = {},
      onArticleClick = {},
      onAccountClick = {},
      accountEmail = "reader@example.com",
    )
  }
}
