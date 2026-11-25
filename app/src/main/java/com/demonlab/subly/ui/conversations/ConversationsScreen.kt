package com.demonlab.subly.ui.conversations

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.demonlab.subly.R
import com.demonlab.subly.data.Conversation
import com.demonlab.subly.data.SmsRepository
import com.demonlab.subly.ui.components.ConversationAvatar
import com.demonlab.subly.ui.components.EmptyState
import com.demonlab.subly.ui.components.RoleBanner
import com.demonlab.subly.util.TimeFormat

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ConversationsScreen(
  repository: SmsRepository,
  isDefaultSms: Boolean,
  refreshToken: Int,
  onRequestDefaultSms: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenConversation: (threadId: Long, address: String) -> Unit,
  onNewMessage: () -> Unit,
) {
  val viewModel: ConversationsViewModel = viewModel(
    factory = ConversationsViewModel.factory(repository),
  )
  val state by viewModel.state.collectAsStateWithLifecycle()

  LaunchedEffect(refreshToken) {
    viewModel.refresh()
  }

  var searching by rememberSaveable { mutableStateOf(false) }
  var query by rememberSaveable { mutableStateOf("") }
  val keyboardController = LocalSoftwareKeyboardController.current
  val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

  LaunchedEffect(state.query) {
    query = state.query
  }

  Scaffold(
    modifier = Modifier
      .fillMaxSize()
      .nestedScroll(scrollBehavior.nestedScrollConnection),
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      if (searching) {
        SearchHeader(
          query = query,
          onQueryChange = {
            query = it
            viewModel.setQuery(it)
          },
          onClose = {
            searching = false
            query = ""
            viewModel.setQuery("")
            keyboardController?.hide()
          },
        )
      } else {
        LargeFlexibleTopAppBar(
          title = { Text(stringResource(R.string.conversations_title)) },
          subtitle = {
            Text(
              if (state.unreadCount > 0) {
                pluralStringResource(
                  R.plurals.conversations_unread,
                  state.unreadCount,
                  state.unreadCount,
                )
              } else {
                stringResource(R.string.conversations_all_read)
              },
            )
          },
          actions = {
            FilledTonalIconButton(
              onClick = { searching = true },
              shape = CircleShape,
              ) {
              Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = stringResource(R.string.search_conversations),
              )
            }
            FilledTonalIconButton(
              onClick = onOpenSettings,
              shape = CircleShape,
              ) {
              Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = stringResource(R.string.settings_title),
              )
            }
          },
          colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            scrolledContainerColor = MaterialTheme.colorScheme.background,
          ),
          scrollBehavior = scrollBehavior,
        )
      }
    },
    floatingActionButton = {
      ExtendedFloatingActionButton(
        onClick = onNewMessage,
        icon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
        text = { Text(stringResource(R.string.new_message)) },
        shape = RoundedCornerShape(22.dp),
      )
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
      contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 104.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      if (!isDefaultSms) {
        item(key = "role_banner") {
          RoleBanner(
            onActivate = onRequestDefaultSms,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
          )
        }
      }

      when {
        state.loading -> item(key = "loading") {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 64.dp),
            contentAlignment = Alignment.Center,
          ) {
            CircularProgressIndicator()
          }
        }

        state.error -> item(key = "error") {
          EmptyState(
            icon = Icons.Rounded.ErrorOutline,
            title = stringResource(R.string.error_generic),
            body = "",
            actionLabel = stringResource(R.string.retry),
            onAction = viewModel::refresh,
            modifier = Modifier.padding(top = 32.dp),
          )
        }

        state.conversations.isEmpty() -> item(key = "empty") {
          EmptyState(
            icon = Icons.Rounded.ChatBubble,
            title = stringResource(R.string.empty_title),
            body = stringResource(R.string.empty_body),
            actionLabel = stringResource(R.string.empty_cta),
            onAction = onNewMessage,
            modifier = Modifier.padding(top = 32.dp),
          )
        }

        state.filtered.isEmpty() -> item(key = "no_results") {
          EmptyState(
            icon = Icons.Rounded.Search,
            title = stringResource(R.string.no_results),
            body = stringResource(R.string.no_results_body),
            modifier = Modifier.padding(top = 32.dp),
          )
        }

        else -> items(
          items = state.filtered,
          key = { it.threadId },
        ) { conversation ->
          ConversationRow(
            conversation = conversation,
            onClick = { onOpenConversation(conversation.threadId, conversation.address) },
            modifier = Modifier.animateItem(),
          )
        }
      }
    }
  }
}

@Composable
private fun SearchHeader(
  query: String,
  onQueryChange: (String) -> Unit,
  onClose: () -> Unit,
) {
  val focusRequester = remember { FocusRequester() }
  LaunchedEffect(Unit) { focusRequester.requestFocus() }

  Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .statusBarsPadding()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      TextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
          .weight(1f)
          .focusRequester(focusRequester),
        singleLine = true,
        shape = CircleShape,
        placeholder = { Text(stringResource(R.string.search_conversations)) },
        leadingIcon = {
          Icon(Icons.Rounded.Search, contentDescription = null)
        },
        trailingIcon = {
          if (query.isNotEmpty()) {
            FilledTonalIconButton(
              onClick = { onQueryChange("") },
              shape = CircleShape,
              ) {
              Icon(Icons.Rounded.Close, contentDescription = null)
            }
          } else {
            FilledTonalIconButton(
              onClick = onClose,
              shape = CircleShape,
              ) {
              Icon(Icons.Rounded.Close, contentDescription = null)
            }
          }
        },
        colors = TextFieldDefaults.colors(
          focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
          unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
          focusedIndicatorColor = Color.Transparent,
          unfocusedIndicatorColor = Color.Transparent,
        ),
      )
    }
  }
}

@Composable
private fun ConversationRow(
  conversation: Conversation,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val unread = conversation.unreadCount > 0
  Surface(
    onClick = onClick,
    modifier = modifier.padding(horizontal = 2.dp),
    shape = RoundedCornerShape(24.dp),
    color = if (unread) {
      MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
      Color.Transparent
    },
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 11.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      ConversationAvatar(
        name = conversation.displayName,
        address = conversation.address,
      )
      Spacer(Modifier.width(14.dp))
      Column(modifier = Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = conversation.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (unread) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          Spacer(Modifier.width(8.dp))
          Text(
            text = TimeFormat.conversationTime(conversation.date),
            style = MaterialTheme.typography.labelSmall,
            color = if (unread) {
              MaterialTheme.colorScheme.primary
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant
            },
            fontWeight = if (unread) FontWeight.Bold else FontWeight.Normal,
          )
        }
        Spacer(Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = if (conversation.isOutgoing && conversation.snippet.isNotBlank()) {
              stringResource(R.string.you_prefix, conversation.snippet)
            } else {
              conversation.snippet.ifBlank {
                stringResource(if (conversation.hasMms) R.string.mms_short else R.string.sms_short)
              }
            },
            style = MaterialTheme.typography.bodyMedium,
            color = if (unread) {
              MaterialTheme.colorScheme.onSurface
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          if (unread) {
            Spacer(Modifier.width(8.dp))
            Badge(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
              Text(
                text = if (conversation.unreadCount > 99) "99+" else conversation.unreadCount.toString(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
              )
            }
          }
        }
      }
    }
  }
}
