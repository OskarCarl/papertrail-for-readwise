package app.papertrail.reader.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import app.papertrail.reader.data.ArticleLocation
import app.papertrail.reader.data.SampleArticles
import app.papertrail.reader.ui.eink.PapertrailTheme
import kotlinx.coroutines.flow.flowOf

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
      onSettingsClick = {},
      accountEmail = "reader@example.com",
    )
  }
}
