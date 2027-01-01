package app.papertrail.reader.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import app.papertrail.reader.R
import app.papertrail.reader.auth.AuthRepository
import app.papertrail.reader.auth.model.AuthState
import app.papertrail.reader.data.ArticleRepository
import app.papertrail.reader.data.image.ReaderImageStore
import app.papertrail.reader.settings.SettingsRepository
import app.papertrail.reader.ui.about.AboutScreen
import app.papertrail.reader.ui.account.AccountScreen
import app.papertrail.reader.ui.account.AccountViewModel
import app.papertrail.reader.ui.login.LoginScreen
import app.papertrail.reader.ui.login.LoginViewModel
import app.papertrail.reader.ui.login.createLoginLongPressAction
import app.papertrail.reader.ui.main.MainScreen
import app.papertrail.reader.ui.main.MainToastMessage
import app.papertrail.reader.ui.main.MainViewModel
import app.papertrail.reader.ui.reader.ReaderScreen
import app.papertrail.reader.ui.reader.ReaderViewModel
import app.papertrail.reader.ui.settings.SettingsScreen
import app.papertrail.reader.ui.settings.SettingsViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.Serializable

@Serializable
object LoginRoute : NavKey

@Serializable
object MainRoute : NavKey

@Serializable
object AccountRoute : NavKey

@Serializable
object SettingsRoute : NavKey

@Serializable
object AboutRoute : NavKey

@Serializable
data class ReaderRoute(val articleId: String) : NavKey

@Composable
fun PapertrailApp(
  authRepository: AuthRepository,
  articleRepository: ArticleRepository,
  settingsRepository: SettingsRepository,
  readerImageStore: ReaderImageStore,
  logoutScope: CoroutineScope,
) {
  val authState by authRepository.state.collectAsStateWithLifecycle()
  val accountProfile by authRepository.accountProfile.collectAsStateWithLifecycle()
  var feedbackMessage by remember { mutableStateOf<String?>(null) }
  var mainToastMessage by remember { mutableStateOf<MainToastMessage?>(null) }
  val onMainToastMessageChange = remember {
    { message: MainToastMessage? -> mainToastMessage = message }
  }
  val backStack = rememberNavBackStack(LoginRoute)
  // Required order: the ViewModel decorator depends on the SaveableStateHolder
  // decorator being present (SavedStateHandle support), otherwise it crashes.
  val saveableStateDecorator = rememberSaveableStateHolderNavEntryDecorator<NavKey>()
  val viewModelDecorator = rememberViewModelStoreNavEntryDecorator<NavKey>()

  // Auth state is the source of truth for the top-level destination. Login
  // clears the back stack so Back never returns to the Login screen (ADR-0030).
  // An authenticated stack restored after a configuration change is left intact.
  LaunchedEffect(authState) {
    when (authState) {
      AuthState.LoggedIn -> {
        if (backStack.isEmpty() || backStack.lastOrNull() == LoginRoute) {
          backStack.clear()
          backStack.add(MainRoute)
        }
      }

      AuthState.LoggedOut -> {
        feedbackMessage = null
        mainToastMessage = null
        backStack.clear()
        backStack.add(LoginRoute)
      }

      else -> Unit
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    when (authState) {
      AuthState.Unknown -> Text(text = stringResource(R.string.checking_session))

      else -> NavDisplay(
        modifier = Modifier.fillMaxSize(),
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        transitionSpec = { EnterTransition.None togetherWith ExitTransition.None },
        popTransitionSpec = { EnterTransition.None togetherWith ExitTransition.None },
        predictivePopTransitionSpec = { _ ->
          EnterTransition.None togetherWith ExitTransition.None
        },
        entryDecorators = listOf(saveableStateDecorator, viewModelDecorator),
        entryProvider = entryProvider {
          entry<LoginRoute> {
            val viewModel: LoginViewModel =
              viewModel(factory = LoginViewModel.factory(authRepository))
            val onSignInLongPress = remember(authRepository, logoutScope) {
              createLoginLongPressAction(
                authRepository = authRepository,
                scope = logoutScope,
                feedbackDispatcher = Dispatchers.Main,
              ) { message ->
                feedbackMessage = message
              }
            }
            LoginScreen(
              viewModel = viewModel,
              onSignInLongPress = onSignInLongPress,
            )
          }
          entry<MainRoute> {
            val viewModel: MainViewModel = viewModel(
              factory = MainViewModel.factory(articleRepository, settingsRepository),
            )
            MainScreen(
              viewModel = viewModel,
              onAccountClick = { backStack.add(AccountRoute) },
              onSettingsClick = { backStack.add(SettingsRoute) },
              accountEmail = accountProfile?.email,
              onArticleClick = { articleId -> backStack.add(ReaderRoute(articleId)) },
              onToastMessageChange = onMainToastMessageChange,
            )
          }
          entry<AccountRoute> {
            val viewModel: AccountViewModel =
              viewModel(factory = AccountViewModel.factory(authRepository, logoutScope))
            AccountScreen(
              viewModel = viewModel,
              onBack = { backStack.removeLastOrNull() },
            )
          }
          entry<SettingsRoute> {
            val viewModel: SettingsViewModel =
              viewModel(factory = SettingsViewModel.factory(settingsRepository))
            SettingsScreen(
              viewModel = viewModel,
              onBack = { backStack.removeLastOrNull() },
              onAbout = { backStack.add(AboutRoute) },
            )
          }
          entry<AboutRoute> {
            AboutScreen(onBack = { backStack.removeLastOrNull() })
          }
          entry<ReaderRoute> { route ->
            val viewModel: ReaderViewModel = viewModel(
              factory = ReaderViewModel.factory(
                articleRepository = articleRepository,
                settingsRepository = settingsRepository,
                articleId = route.articleId,
                imageStore = readerImageStore,
              ),
            )
            ReaderScreen(
              viewModel = viewModel,
              onBack = { backStack.removeLastOrNull() },
            )
          }
        },
      )
    }

    AppFeedbackToast(
      message = feedbackMessage,
      isBlocked = mainToastMessage != null,
      onDismiss = { feedbackMessage = null },
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .navigationBarsPadding()
        // Clear the main screen's persistent bottom bar and system navigation inset.
        .padding(start = 16.dp, end = 16.dp, bottom = 72.dp),
    )
  }
}
