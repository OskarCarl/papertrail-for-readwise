package app.papertrail.reader.ui.about

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.papertrail.reader.R
import app.papertrail.reader.ui.eink.EinkBlack
import app.papertrail.reader.ui.eink.EinkButton
import app.papertrail.reader.ui.eink.EinkExpansionPanel
import app.papertrail.reader.ui.eink.EinkExpansionPanelShape
import app.papertrail.reader.ui.eink.EinkWhite
import app.papertrail.reader.ui.eink.PapertrailTheme
import com.mikepenz.aboutlibraries.Libs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class AboutNoticesUiState(
  val notices: List<AboutNotice> = emptyList(),
  val isLoading: Boolean = true,
  val hasError: Boolean = false,
)

@Composable
fun AboutScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
  val context = LocalContext.current
  val packageInfo = remember(context) {
    context.packageManager.getPackageInfo(context.packageName, 0)
  }
  val noticesState by produceState(AboutNoticesUiState(), context) {
    value = try {
      val notices = withContext(Dispatchers.IO) { loadAboutNotices(context) }
      AboutNoticesUiState(notices = notices, isLoading = false)
    } catch (error: CancellationException) {
      throw error
    } catch (_: Exception) {
      AboutNoticesUiState(isLoading = false, hasError = true)
    }
  }
  val repositoryUrl = stringResource(R.string.about_repository_url)
  var repositoryError by rememberSaveable { mutableStateOf(false) }

  AboutContent(
    versionName = packageInfo.versionName.orEmpty(),
    versionCode = packageInfo.longVersionCode,
    repositoryUrl = repositoryUrl,
    noticesState = noticesState,
    repositoryError = repositoryError,
    onBack = onBack,
    onRepositoryClick = {
      repositoryError = !openExternalUrl(context, repositoryUrl)
    },
    modifier = modifier,
  )
}

@Composable
internal fun AboutContent(
  versionName: String,
  versionCode: Long,
  repositoryUrl: String,
  noticesState: AboutNoticesUiState,
  onBack: () -> Unit,
  onRepositoryClick: () -> Unit,
  modifier: Modifier = Modifier,
  repositoryError: Boolean = false,
  initialLicensesExpanded: Boolean = false,
) {
  var licensesExpanded by rememberSaveable { mutableStateOf(initialLicensesExpanded) }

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
            text = stringResource(R.string.about),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(start = 16.dp),
          )
        }
        HorizontalDivider(thickness = 1.dp, color = EinkBlack)
      }
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .navigationBarsPadding(),
      contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item {
        Column(modifier = Modifier.fillMaxWidth()) {
          Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = stringResource(R.string.about_description),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
          )
          AboutDetail(
            label = stringResource(R.string.about_version),
            value = "$versionName ($versionCode)",
          )
          AboutDetail(
            label = stringResource(R.string.about_developer),
            value = stringResource(R.string.about_developer_name),
          )
          AboutDetail(
            label = stringResource(R.string.about_license),
            value = stringResource(R.string.about_license_name),
          )
          AboutDetail(
            label = stringResource(R.string.about_source_repository),
            value = repositoryUrl,
          )
        }
      }
      item {
        EinkButton(
          text = stringResource(R.string.about_open_repository),
          onClick = onRepositoryClick,
          modifier = Modifier.fillMaxWidth(),
          shape = EinkExpansionPanelShape,
        )
      }
      if (repositoryError) {
        item {
          Text(
            text = stringResource(R.string.about_repository_error),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }
      item {
        EinkExpansionPanel(
          title = stringResource(R.string.about_third_party_licenses),
          expanded = licensesExpanded,
          onExpandedChange = { licensesExpanded = it },
        ) {
          val status = when {
            noticesState.isLoading -> stringResource(R.string.about_loading_licenses)

            noticesState.hasError -> stringResource(R.string.about_licenses_error)

            else -> pluralStringResource(
              R.plurals.about_notice_count,
              noticesState.notices.size,
              noticesState.notices.size,
            )
          }
          Text(
            text = status,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(16.dp),
          )
        }
      }
      // Sibling items keep all notices in the page's single lazy scroll container.
      if (licensesExpanded && !noticesState.isLoading && !noticesState.hasError) {
        items(items = noticesState.notices, key = { it.id }) { notice ->
          AboutNoticeCard(notice = notice)
        }
      }
    }
  }
}

@Composable
private fun AboutDetail(label: String, value: String) {
  Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
    Text(text = label, style = MaterialTheme.typography.titleMedium)
    Text(
      text = value,
      style = MaterialTheme.typography.bodyLarge,
      modifier = Modifier.padding(top = 4.dp),
    )
  }
}

@Composable
private fun AboutNoticeCard(notice: AboutNotice) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(EinkExpansionPanelShape)
      .background(EinkWhite)
      .border(width = 1.dp, color = EinkBlack, shape = EinkExpansionPanelShape)
      .padding(16.dp),
  ) {
    Text(
      text = notice.name,
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.Bold,
    )
    notice.version?.let {
      Text(
        text = stringResource(R.string.about_notice_version, it),
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(top = 4.dp),
      )
    }
    notice.authors?.let {
      Text(
        text = stringResource(R.string.about_notice_authors, it),
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(top = 8.dp),
      )
    }
    notice.sourceUrl?.let {
      Text(
        text = stringResource(R.string.about_notice_source, it),
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(top = 8.dp),
      )
    }
    if (notice.licenses.isEmpty()) {
      Text(
        text = stringResource(R.string.about_license_text_unavailable),
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(top = 12.dp),
      )
    }
    notice.licenses.forEach { license ->
      HorizontalDivider(
        thickness = 1.dp,
        color = EinkBlack,
        modifier = Modifier.padding(vertical = 12.dp),
      )
      Text(
        text = license.name,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
      )
      license.url?.let {
        Text(
          text = it,
          style = MaterialTheme.typography.bodyMedium,
          modifier = Modifier.padding(top = 4.dp),
        )
      }
      Text(
        text = license.text?.takeIf { it.isNotBlank() }
          ?: stringResource(R.string.about_license_text_unavailable),
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(top = 8.dp),
      )
    }
  }
}

internal fun openExternalUrl(context: Context, url: String): Boolean {
  val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
  return try {
    context.startActivity(intent)
    true
  } catch (_: ActivityNotFoundException) {
    false
  }
}

internal fun loadAboutNotices(context: Context): List<AboutNotice> {
  val json = context.resources.openRawResource(R.raw.aboutlibraries)
    .bufferedReader()
    .use { it.readText() }
  return Libs.Builder().withJson(json).build().toAboutNotices()
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun AboutScreenPreview() {
  PapertrailTheme {
    AboutContent(
      versionName = "1.0",
      versionCode = 1,
      repositoryUrl = "https://github.com/OskarCarl/papertrail-for-readwise",
      noticesState = AboutNoticesUiState(
        notices = listOf(
          AboutNotice(
            id = "preview",
            name = "Example library",
            version = "1.0.0",
            authors = "Example author",
            sourceUrl = "https://example.com",
            licenses = listOf(
              AboutLicenseNotice(
                name = "MIT",
                url = "https://opensource.org/license/mit",
                text = "Preview license text",
              ),
            ),
          ),
        ),
        isLoading = false,
      ),
      onBack = {},
      onRepositoryClick = {},
      initialLicensesExpanded = true,
    )
  }
}
