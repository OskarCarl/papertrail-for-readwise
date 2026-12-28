package app.papertrail.reader.ui.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.papertrail.reader.R
import app.papertrail.reader.ui.theme.PapertrailTheme

@Composable
fun MainScreen(onLogout: () -> Unit = {}, modifier: Modifier = Modifier) {
  Scaffold(modifier = modifier) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .padding(32.dp),
      verticalArrangement = Arrangement.Center,
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = stringResource(R.string.app_name),
        style = MaterialTheme.typography.headlineLarge,
      )
      Text(
        text = stringResource(R.string.app_tagline),
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.padding(top = 16.dp),
      )
      // Temporary until the Settings view exists — login/logout live there (ADR-0009).
      Button(
        onClick = onLogout,
        modifier = Modifier
          .padding(top = 32.dp)
          .heightIn(min = 56.dp),
      ) {
        Text(text = stringResource(R.string.log_out))
      }
    }
  }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun MainScreenPreview() {
  PapertrailTheme { MainScreen() }
}
