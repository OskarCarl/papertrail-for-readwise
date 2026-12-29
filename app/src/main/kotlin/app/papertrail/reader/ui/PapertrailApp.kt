package app.papertrail.reader.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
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
import app.papertrail.reader.ui.account.AccountScreen
import app.papertrail.reader.ui.account.AccountViewModel
import app.papertrail.reader.ui.login.LoginScreen
import app.papertrail.reader.ui.login.LoginViewModel
import app.papertrail.reader.ui.main.MainScreen
import app.papertrail.reader.ui.main.MainViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.Serializable

@Serializable
object LoginRoute : NavKey

@Serializable
object MainRoute : NavKey

@Serializable
object AccountRoute : NavKey

@Composable
fun PapertrailApp(
  authRepository: AuthRepository,
  articleRepository: ArticleRepository,
  logoutScope: CoroutineScope,
) {
  val authState by authRepository.state.collectAsStateWithLifecycle()
  val accountProfile by authRepository.accountProfile.collectAsStateWithLifecycle()
  val backStack = rememberNavBackStack(LoginRoute)
  // Required order: the ViewModel decorator depends on the SaveableStateHolder
  // decorator being present (SavedStateHandle support), otherwise it crashes.
  val saveableStateDecorator = rememberSaveableStateHolderNavEntryDecorator<NavKey>()
  val viewModelDecorator = rememberViewModelStoreNavEntryDecorator<NavKey>()

  // Auth state is the source of truth for the top-level destination. Login
  // clears the back stack so Back never returns to the Login screen (ADR-0030).
  LaunchedEffect(authState) {
    when (authState) {
      AuthState.LoggedIn -> {
        backStack.clear()
        backStack.add(MainRoute)
      }

      AuthState.LoggedOut -> {
        backStack.clear()
        backStack.add(LoginRoute)
      }

      else -> Unit
    }
  }

  when (authState) {
    AuthState.Unknown -> Text(text = stringResource(R.string.checking_session))

    else -> NavDisplay(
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
          LoginScreen(viewModel)
        }
        entry<MainRoute> {
          val viewModel: MainViewModel =
            viewModel(factory = MainViewModel.factory(articleRepository))
          MainScreen(
            viewModel = viewModel,
            onAccountClick = { backStack.add(AccountRoute) },
            accountEmail = accountProfile?.email,
            // Reader navigation will be connected with the Reader View.
            onArticleClick = {},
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
      },
    )
  }
}
