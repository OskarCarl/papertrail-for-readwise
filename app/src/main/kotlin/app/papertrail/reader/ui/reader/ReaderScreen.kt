package app.papertrail.reader.ui.reader

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.papertrail.reader.R
import app.papertrail.reader.data.Article
import app.papertrail.reader.data.image.ReaderImageStore
import app.papertrail.reader.settings.ReaderPageTurnLayout
import app.papertrail.reader.settings.ReaderSettings
import app.papertrail.reader.ui.eink.EinkBlack
import app.papertrail.reader.ui.eink.EinkButton
import app.papertrail.reader.ui.eink.EinkFullRoundShape
import app.papertrail.reader.ui.eink.EinkWhite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val PAGING_BUTTON_SIZE = 56.dp
private val PAGING_BUTTON_GAP = 8.dp
private val PAGING_BUTTONS_PADDING = 16.dp

/** Free space kept between the page-turn buttons and flowing text. */
private val PAGING_BUTTONS_CLEARANCE = 8.dp

/** Extra breathing room beside the system bars in the text-free bands at the top and bottom. */
private val READER_EDGE_MARGIN_EXTRA = 8.dp

/** Lines of the previous page repeated at the top of the next one (ADR-0012, ADR-0024).
 * Intentionally 0 (off) per ADR-0048; will be user-configurable later per ADR-0012. */
private const val READER_PAGE_OVERLAP_LINES = 0

@Composable
fun ReaderScreen(viewModel: ReaderViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val settings by viewModel.settings.collectAsStateWithLifecycle()
  when (val state = uiState) {
    ReaderUiState.Loading -> {
      ReaderSystemBars(visible = false)
      ReaderStatus(
        message = stringResource(R.string.loading_article),
        onBack = onBack,
        modifier = modifier,
      )
    }

    is ReaderUiState.Error -> {
      ReaderSystemBars(visible = false)
      ReaderError(
        state = state,
        onBack = onBack,
        onRetry = viewModel::retry,
        modifier = modifier,
      )
    }

    is ReaderUiState.Ready -> {
      val readerSettings = settings
      if (readerSettings == null) {
        ReaderSystemBars(visible = false)
        ReaderStatus(
          message = stringResource(R.string.loading_settings),
          onBack = onBack,
          modifier = modifier,
        )
      } else {
        ReaderArticle(
          article = state.article,
          blocks = state.blocks,
          settings = readerSettings,
          imageStore = viewModel.imageStore,
          onBack = onBack,
          modifier = modifier,
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReaderArticle(
  article: Article,
  blocks: List<ReaderBlock>,
  settings: ReaderSettings,
  imageStore: ReaderImageStore?,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val fontFamily = rememberReaderFontFamily(settings.typeface)
  val focusRequester = remember { FocusRequester() }
  var pageIndex by rememberSaveable(article.id) { mutableIntStateOf(0) }
  var pageCount by remember(article.id) { mutableIntStateOf(1) }
  var readerUiVisible by rememberSaveable(article.id) { mutableStateOf(true) }
  val imageStateStore = rememberReaderImageStateStore(article.id)

  fun previousPage() {
    readerUiVisible = false
    if (pageIndex > 0) pageIndex--
  }

  fun nextPage() {
    readerUiVisible = false
    if (pageIndex < pageCount - 1) pageIndex++
  }

  fun toggleReaderUi() {
    readerUiVisible = !readerUiVisible
  }

  LaunchedEffect(article.id) {
    focusRequester.requestFocus()
  }
  ReaderSystemBars(visible = readerUiVisible)

  // Ignoring visibility keeps the margin stable when the system bars are hidden.
  val topMargin = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues()
    .calculateTopPadding() + READER_EDGE_MARGIN_EXTRA
  val bottomMargin = WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues()
    .calculateBottomPadding() + READER_EDGE_MARGIN_EXTRA

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(EinkWhite)
      .onKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
        when (event.key.nativeKeyCode) {
          KeyEvent.KEYCODE_PAGE_UP, KeyEvent.KEYCODE_DPAD_LEFT -> {
            previousPage()
            true
          }

          KeyEvent.KEYCODE_PAGE_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_SPACE -> {
            nextPage()
            true
          }

          else -> false
        }
      }
      .focusRequester(focusRequester)
      .focusable(),
  ) {
    CompositionLocalProvider(LocalReaderImageStateStore provides imageStateStore) {
      // Below the text so links get taps first; text outside links lets taps fall through.
      ReaderTapRegions(
        settings = settings,
        contentDescription = stringResource(
          if (readerUiVisible) R.string.reader_hide_controls else R.string.reader_show_controls,
        ),
        onToggleReaderUi = ::toggleReaderUi,
        onPrevious = ::previousPage,
        onNext = ::nextPage,
      )

      BoxWithConstraints(
        modifier = Modifier.fillMaxSize().padding(top = topMargin, bottom = bottomMargin),
      ) {
        val density = LocalDensity.current
        val viewportHeight = with(density) { maxHeight.roundToPx() }
        val horizontalMargins = with(density) { settings.horizontalMarginsDp.dp.roundToPx() }
        val readingTime = if (article.readingTimeMinutes > 0) {
          "·\u00A0" + stringResource(R.string.reading_time, article.readingTimeMinutes)
        } else {
          null
        }
        val displayBlocks = remember(blocks, readingTime) {
          blocks.map { block ->
            if (block.kind == ReaderBlockKind.AUTHOR) block.copy(trailing = readingTime) else block
          }
        }
        // Collect loaded image dimensions — reading the mutableStateMapOf inside the
        // state store registers a snapshot read, so Compose re-runs this block (and
        // remeasurement + pagination) whenever an image finishes loading (ADR-0024).
        val loadedImages = buildMap {
          displayBlocks.forEach { block ->
            if (block.kind == ReaderBlockKind.IMAGE && block.image != null) {
              val state = imageStateStore.stateFor(block.image.url)
              val widthPx = state.widthPx
              val heightPx = state.heightPx
              if (widthPx != null && heightPx != null && widthPx > 0 && heightPx > 0) {
                put(block.image.url, LoadedImageDimensions(widthPx, heightPx))
              }
            }
          }
        }
        val measuredBlocks = rememberMeasuredReaderBlocks(
          blocks = displayBlocks,
          settings = settings,
          fontFamily = fontFamily,
          availableTextWidthPx = constraints.maxWidth - horizontalMargins * 2,
          availablePageHeightPx = viewportHeight,
          loadedImages = loadedImages,
        )
        val buttonsZone = if (settings.showPagingButtons) {
          with(density) {
            // Text must clear the buttons' column (edge padding + button) and their stacked height.
            val inset = (
              (PAGING_BUTTONS_PADDING + PAGING_BUTTON_SIZE + PAGING_BUTTONS_CLEARANCE).roundToPx() -
                horizontalMargins
              ).coerceAtMost((constraints.maxWidth - horizontalMargins * 2) / 2)
            // The page area is READER_EDGE_MARGIN_EXTRA from the screen edge the buttons sit near.
            val height = (
              PAGING_BUTTONS_PADDING - READER_EDGE_MARGIN_EXTRA + PAGING_BUTTON_SIZE * 2 +
                PAGING_BUTTON_GAP + PAGING_BUTTONS_CLEARANCE
              ).roundToPx()
            when {
              inset <= 0 -> null

              settings.pageTurnLayout == ReaderPageTurnLayout.STANDARD ->
                ReaderTextZone(viewportHeight - height, viewportHeight, inset)

              else -> ReaderTextZone(0, height, inset)
            }
          }
        } else {
          null
        }
        val pages by produceState(
          initialValue = emptyList<List<ReaderPageBlock>>(),
          measuredBlocks,
          viewportHeight,
          buttonsZone,
        ) {
          // Re-wrapping text around the buttons measures text, so keep this off the main thread.
          value = measuredBlocks?.let {
            withContext(Dispatchers.Default) {
              paginateReaderBlocks(it, viewportHeight, READER_PAGE_OVERLAP_LINES, buttonsZone)
            }
          }.orEmpty()
        }
        LaunchedEffect(pages) {
          // Pages are empty while (re)measuring; keep the current page index until real pages exist.
          if (pages.isEmpty()) return@LaunchedEffect
          pageCount = pages.size
          if (pageIndex >= pageCount) pageIndex = pageCount - 1
        }
        if (pages.isEmpty()) {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(text = stringResource(R.string.loading_article))
          }
        } else {
          CompositionLocalProvider(LocalUriHandler provides rememberSafeUriHandler()) {
            ReaderPageText(
              blocks = pages[pageIndex.coerceIn(pages.indices)],
              settings = settings,
              fontFamily = fontFamily,
              imageStore = imageStore,
              articleId = article.id,
              modifier = Modifier.fillMaxSize(),
            )
          }
        }
      }

      if (readerUiVisible) {
        ReaderTopBar(
          onBack = onBack,
          modifier = Modifier.align(Alignment.TopCenter),
          actions = if (
            settings.showPagingButtons &&
            settings.pageTurnLayout == ReaderPageTurnLayout.SWITCHED
          ) {
            {
              ReaderPagingButtons(
                pageIndex = pageIndex,
                pageCount = pageCount,
                pageTurnLayout = settings.pageTurnLayout,
                onPrevious = ::previousPage,
                onNext = ::nextPage,
                applyLayoutInsets = false,
              )
            }
          } else {
            null
          },
        )
        ReaderPageCountPill(
          pageIndex = pageIndex,
          pageCount = pageCount,
          modifier = Modifier.align(Alignment.BottomCenter),
        )
      }

      if (
        settings.showPagingButtons &&
        (settings.pageTurnLayout == ReaderPageTurnLayout.STANDARD || !readerUiVisible)
      ) {
        ReaderPagingButtons(
          pageIndex = pageIndex,
          pageCount = pageCount,
          pageTurnLayout = settings.pageTurnLayout,
          onPrevious = ::previousPage,
          onNext = ::nextPage,
          modifier = Modifier.align(
            if (settings.pageTurnLayout == ReaderPageTurnLayout.STANDARD) {
              Alignment.BottomEnd
            } else {
              Alignment.TopEnd
            },
          ),
        )
      }
    } // CompositionLocalProvider(LocalReaderImageStateStore)
  }
}

/** Opens links externally, ignoring those no installed app can handle instead of crashing. */
@Composable
private fun rememberSafeUriHandler(): UriHandler {
  val delegate = LocalUriHandler.current
  return remember(delegate) {
    object : UriHandler {
      override fun openUri(uri: String) {
        try {
          delegate.openUri(uri)
        } catch (_: ActivityNotFoundException) {
          // No activity can handle this link.
        } catch (_: IllegalArgumentException) {
          // Malformed URI.
        }
      }
    }
  }
}

@Composable
private fun ReaderTapRegions(
  settings: ReaderSettings,
  contentDescription: String,
  onToggleReaderUi: () -> Unit,
  onPrevious: () -> Unit,
  onNext: () -> Unit,
) {
  val previousOnTop = settings.pageTurnLayout == ReaderPageTurnLayout.STANDARD
  val pagingEnabled = settings.pageTurnTapRegionsEnabled
  Box(modifier = Modifier.fillMaxSize()) {
    ReaderPageTapRegion(
      contentDescription = stringResource(
        if (previousOnTop) R.string.reader_previous_page else R.string.reader_next_page,
      ),
      enabled = pagingEnabled,
      onClick = if (previousOnTop) onPrevious else onNext,
      modifier = Modifier
        .align(Alignment.TopCenter)
        .fillMaxWidth()
        .fillMaxHeight(0.25f),
    )
    ReaderPageTapRegion(
      contentDescription = stringResource(
        if (previousOnTop) R.string.reader_next_page else R.string.reader_previous_page,
      ),
      enabled = pagingEnabled,
      onClick = if (previousOnTop) onNext else onPrevious,
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth()
        .fillMaxHeight(0.25f),
    )
    ReaderPageTapRegion(
      contentDescription = stringResource(R.string.reader_previous_page),
      enabled = pagingEnabled,
      onClick = onPrevious,
      modifier = Modifier
        .align(Alignment.CenterStart)
        .fillMaxWidth(0.25f)
        .fillMaxHeight(0.5f),
    )
    ReaderPageTapRegion(
      contentDescription = stringResource(R.string.reader_next_page),
      enabled = pagingEnabled,
      onClick = onNext,
      modifier = Modifier
        .align(Alignment.CenterEnd)
        .fillMaxWidth(0.25f)
        .fillMaxHeight(0.5f),
    )
    Box(
      modifier = Modifier
        .align(Alignment.Center)
        .fillMaxWidth(0.5f)
        .fillMaxHeight(0.5f)
        .semantics { this.contentDescription = contentDescription }
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onToggleReaderUi,
        ),
    )
  }
}

@Composable
private fun ReaderPageTapRegion(
  contentDescription: String,
  enabled: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier
      .semantics { this.contentDescription = contentDescription }
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        enabled = enabled,
        onClick = onClick,
      ),
  )
}

// Ignoring visibility places the controls where the bars will appear, so nothing shifts.
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReaderTopBar(
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
  actions: (@Composable () -> Unit)? = null,
) {
  Column(
    modifier = modifier
      .fillMaxWidth()
      .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility),
  ) {
    if (actions == null) {
      ReaderBackButton(
        onBack = onBack,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
      )
    } else {
      Layout(
        content = {
          ReaderBackButton(
            onBack = onBack,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
          )
          actions()
        },
      ) { measurables, constraints ->
        val childConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val back = measurables[0].measure(childConstraints)
        val pagingButtons = measurables[1].measure(childConstraints)
        val buttonsY = if (back.width + pagingButtons.width <= constraints.maxWidth) {
          0
        } else {
          back.height
        }
        val contentHeight = maxOf(back.height, buttonsY + pagingButtons.height)
        layout(constraints.maxWidth, contentHeight) {
          back.placeRelative(x = 0, y = 0)
          pagingButtons.placeRelative(x = constraints.maxWidth - pagingButtons.width, y = buttonsY)
        }
      }
    }
  }
}

@Composable
private fun ReaderBackButton(onBack: () -> Unit, modifier: Modifier = Modifier) {
  EinkButton(
    onClick = onBack,
    modifier = modifier.size(56.dp),
    icon = Icons.AutoMirrored.Outlined.ArrowBack,
    iconContentDescription = stringResource(R.string.back),
    contentPadding = PaddingValues(16.dp),
    shape = CircleShape,
  )
}

// Ignoring visibility keeps the buttons in place while the system bars toggle.
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReaderPagingButtons(
  pageIndex: Int,
  pageCount: Int,
  pageTurnLayout: ReaderPageTurnLayout,
  onPrevious: () -> Unit,
  onNext: () -> Unit,
  modifier: Modifier = Modifier,
  applyLayoutInsets: Boolean = true,
) {
  Column(
    modifier = modifier
      .then(
        if (!applyLayoutInsets) {
          Modifier
        } else if (pageTurnLayout == ReaderPageTurnLayout.STANDARD) {
          Modifier.windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
        } else {
          Modifier.windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
        },
      )
      .padding(PAGING_BUTTONS_PADDING),
    verticalArrangement = Arrangement.spacedBy(PAGING_BUTTON_GAP),
  ) {
    EinkButton(
      onClick = onPrevious,
      enabled = pageIndex > 0,
      modifier = Modifier.size(PAGING_BUTTON_SIZE),
      icon = Icons.Outlined.KeyboardArrowUp,
      iconContentDescription = stringResource(R.string.reader_previous_page),
      contentPadding = PaddingValues(16.dp),
      shape = CircleShape,
    )
    EinkButton(
      onClick = onNext,
      enabled = pageIndex < pageCount - 1,
      modifier = Modifier.size(PAGING_BUTTON_SIZE),
      icon = Icons.Outlined.KeyboardArrowDown,
      iconContentDescription = stringResource(R.string.reader_next_page),
      contentPadding = PaddingValues(16.dp),
      shape = CircleShape,
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReaderPageCountPill(pageIndex: Int, pageCount: Int, modifier: Modifier = Modifier) {
  Text(
    text = stringResource(R.string.reader_page_count, pageIndex + 1, pageCount),
    style = MaterialTheme.typography.bodySmall,
    textAlign = TextAlign.Center,
    modifier = modifier
      .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
      .padding(horizontal = 16.dp, vertical = 20.dp)
      .background(EinkWhite, EinkFullRoundShape)
      .border(1.dp, EinkBlack, EinkFullRoundShape)
      .padding(horizontal = 16.dp, vertical = 8.dp),
  )
}

@Composable
private fun ReaderError(
  state: ReaderUiState.Error,
  onBack: () -> Unit,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val message = when (state.reason) {
    ReaderLoadError.ARTICLE_NOT_FOUND -> stringResource(R.string.reader_article_not_found)
    ReaderLoadError.CONTENT_UNAVAILABLE -> stringResource(R.string.reader_content_unavailable)
    ReaderLoadError.CONTENT_EMPTY -> stringResource(R.string.reader_content_empty)
    ReaderLoadError.LOAD_FAILED -> stringResource(R.string.reader_load_failed)
  }
  ReaderStatus(
    message = message,
    onBack = onBack,
    onRetry = if (state.reason == ReaderLoadError.ARTICLE_NOT_FOUND) null else onRetry,
    modifier = modifier,
  )
}

// The back button must sit exactly where ReaderTopBar puts it, so it doesn't jump on load.
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReaderStatus(
  message: String,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
  onRetry: (() -> Unit)? = null,
) {
  Column(
    modifier = modifier
      .fillMaxSize()
      .background(EinkWhite)
      .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
      .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
      .padding(horizontal = 16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    ReaderBackButton(
      onBack = onBack,
      modifier = Modifier.align(Alignment.Start).padding(vertical = 4.dp),
    )
    Box(
      modifier = Modifier.weight(1f).padding(horizontal = 16.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = message,
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center,
      )
    }
    if (onRetry != null) {
      EinkButton(
        text = stringResource(R.string.retry),
        onClick = onRetry,
        modifier = Modifier.padding(bottom = 56.dp),
      )
    }
  }
}

@Composable
private fun ReaderSystemBars(visible: Boolean) {
  val view = LocalView.current
  val window = view.context.findActivity()?.window
  DisposableEffect(view, window) {
    if (window != null) {
      WindowCompat.getInsetsController(window, view).systemBarsBehavior =
        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }
    onDispose {
      if (window != null) {
        WindowCompat.getInsetsController(window, view).show(WindowInsetsCompat.Type.systemBars())
      }
    }
  }
  LaunchedEffect(view, window, visible) {
    if (window != null) {
      val controller = WindowCompat.getInsetsController(window, view)
      if (visible) {
        controller.show(WindowInsetsCompat.Type.systemBars())
      } else {
        controller.hide(WindowInsetsCompat.Type.systemBars())
      }
    }
  }
}

private fun Context.findActivity(): Activity? = when (this) {
  is Activity -> this
  is ContextWrapper -> baseContext.findActivity()
  else -> null
}
