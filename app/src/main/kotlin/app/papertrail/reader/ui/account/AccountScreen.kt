package app.papertrail.reader.ui.account

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.papertrail.reader.R
import app.papertrail.reader.auth.model.AccountProfile
import app.papertrail.reader.ui.eink.EinkBlack
import app.papertrail.reader.ui.eink.EinkButton
import app.papertrail.reader.ui.eink.EinkWhite
import app.papertrail.reader.ui.eink.PapertrailTheme

@Composable
fun AccountScreen(viewModel: AccountViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
  val accountProfile by viewModel.accountProfile.collectAsStateWithLifecycle()
  val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
  val refreshFailed by viewModel.refreshFailed.collectAsStateWithLifecycle()
  val logoutFailed by viewModel.logoutFailed.collectAsStateWithLifecycle()
  val isLoggingOut by viewModel.isLoggingOut.collectAsStateWithLifecycle()

  AccountContent(
    accountProfile = accountProfile,
    isRefreshing = isRefreshing,
    refreshFailed = refreshFailed,
    logoutFailed = logoutFailed,
    isLoggingOut = isLoggingOut,
    onBack = onBack,
    onRefresh = viewModel::refresh,
    onLogout = viewModel::logout,
    onLogoutErrorDismiss = viewModel::dismissLogoutError,
    modifier = modifier,
  )
}

@Composable
internal fun AccountContent(
  accountProfile: AccountProfile?,
  isRefreshing: Boolean,
  refreshFailed: Boolean,
  logoutFailed: Boolean,
  isLoggingOut: Boolean,
  onBack: () -> Unit,
  onRefresh: () -> Unit,
  onLogout: () -> Unit,
  onLogoutErrorDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Scaffold(
    modifier = modifier,
    topBar = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .background(EinkWhite),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          EinkButton(
            onClick = onBack,
            icon = Icons.AutoMirrored.Outlined.ArrowBack,
            iconContentDescription = stringResource(R.string.back),
          )
          Text(
            text = stringResource(R.string.account),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(start = 16.dp),
          )
        }
        HorizontalDivider(thickness = 1.dp, color = EinkBlack)
      }
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .verticalScroll(rememberScrollState())
        .padding(24.dp),
    ) {
      AccountDetail(
        label = stringResource(R.string.account_email),
        value = accountProfile?.email?.takeIf { it.isNotBlank() }
          ?: stringResource(R.string.account_email_unavailable),
      )
      AccountSectionTitle(text = stringResource(R.string.account_articles))
      AccountDetail(
        label = stringResource(R.string.account_articles_online),
        value = stringResource(R.string.account_value_pending),
      )
      AccountDetail(
        label = stringResource(R.string.account_articles_cached),
        value = stringResource(R.string.account_value_pending),
      )
      AccountSectionTitle(text = stringResource(R.string.account_database_size))
      AccountDetail(
        label = stringResource(R.string.account_database_metadata),
        value = stringResource(R.string.account_value_pending),
      )
      AccountDetail(
        label = stringResource(R.string.account_database_article_contents),
        value = stringResource(R.string.account_value_pending),
      )
      if (refreshFailed) {
        Text(
          text = stringResource(R.string.account_refresh_error),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.error,
          modifier = Modifier.padding(top = 24.dp),
        )
      }
      if (logoutFailed) {
        Text(
          text = stringResource(R.string.logout_error),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.error,
          modifier = Modifier.padding(top = 24.dp),
        )
        EinkButton(
          text = stringResource(R.string.dismiss),
          onClick = onLogoutErrorDismiss,
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        )
      }
      BoxWithConstraints(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 32.dp),
      ) {
        val refreshText = stringResource(
          when {
            isRefreshing -> R.string.refreshing
            refreshFailed -> R.string.retry
            else -> R.string.refresh
          },
        )
        val logoutText =
          stringResource(if (isLoggingOut) R.string.logging_out else R.string.log_out)
        val actions: @Composable (Modifier, Modifier) -> Unit = { refreshModifier, logoutModifier ->
          EinkButton(
            text = refreshText,
            onClick = onRefresh,
            enabled = !isRefreshing && !isLoggingOut,
            icon = Icons.Outlined.Refresh,
            modifier = refreshModifier,
          )
          EinkButton(
            text = logoutText,
            onClick = onLogout,
            enabled = !isRefreshing && !isLoggingOut,
            icon = Icons.Outlined.Logout,
            modifier = logoutModifier,
          )
        }
        if (maxWidth < 360.dp) {
          // Stack before the icon+label pairs become cramped on narrow screens.
          Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            actions(Modifier.fillMaxWidth(), Modifier.fillMaxWidth())
          }
        } else {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            actions(Modifier.weight(1f), Modifier.weight(1f))
          }
        }
      }
    }
  }
}

@Composable
private fun AccountSectionTitle(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.titleLarge,
    modifier = Modifier
      .fillMaxWidth()
      .padding(top = 24.dp, bottom = 8.dp),
  )
}

@Composable
private fun AccountDetail(label: String, value: String) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 16.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.titleMedium,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.bodyLarge,
      modifier = Modifier.padding(top = 8.dp),
    )
    HorizontalDivider(
      thickness = 1.dp,
      color = EinkBlack,
      modifier = Modifier.padding(top = 16.dp),
    )
  }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun AccountScreenPreview() {
  PapertrailTheme {
    AccountContent(
      accountProfile = AccountProfile(
        stableId = "preview-stable-id",
        email = "reader@example.com",
        displayName = null,
      ),
      isRefreshing = false,
      refreshFailed = false,
      logoutFailed = false,
      isLoggingOut = false,
      onBack = {},
      onRefresh = {},
      onLogout = {},
      onLogoutErrorDismiss = {},
    )
  }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun AccountScreenUnavailablePreview() {
  PapertrailTheme {
    AccountContent(
      accountProfile = null,
      isRefreshing = false,
      refreshFailed = true,
      logoutFailed = true,
      isLoggingOut = false,
      onBack = {},
      onRefresh = {},
      onLogout = {},
      onLogoutErrorDismiss = {},
    )
  }
}

@Preview(showBackground = true, widthDp = 320)
@Composable
private fun AccountScreenNarrowPreview() {
  PapertrailTheme {
    AccountContent(
      accountProfile = null,
      isRefreshing = false,
      refreshFailed = false,
      logoutFailed = false,
      isLoggingOut = false,
      onBack = {},
      onRefresh = {},
      onLogout = {},
      onLogoutErrorDismiss = {},
    )
  }
}
