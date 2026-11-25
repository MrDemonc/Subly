package com.demonlab.subly.ui.conversation

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.demonlab.subly.R
import com.demonlab.subly.data.Message
import com.demonlab.subly.data.SmsRepository
import com.demonlab.subly.ui.components.ConversationAvatar
import com.demonlab.subly.ui.components.EmptyState
import com.demonlab.subly.util.SmsCounter
import com.demonlab.subly.util.TimeFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationScreen(
  repository: SmsRepository,
  isDefaultSms: Boolean,
  threadId: Long,
  address: String,
  onRequestDefaultSms: () -> Unit,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val viewModel: ConversationViewModel = viewModel(
    factory = ConversationViewModel.factory(repository, context, threadId, address),
  )
  val state by viewModel.state.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  val clipboard = LocalClipboard.current

  LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
    viewModel.refresh()
  }

  var showRoleDialog by remember { mutableStateOf(false) }
  var showDeleteDialog by remember { mutableStateOf(false) }
  var menuExpanded by remember { mutableStateOf(false) }

  val copiedLabel = stringResource(R.string.copied)
  val sendFailed = stringResource(R.string.send_failed)

  LaunchedEffect(viewModel) {
    viewModel.events.collect { event ->
      when (event) {
        ConversationEvent.SendFailed -> snackbarHostState.showSnackbar(sendFailed)
        ConversationEvent.Deleted -> onBack()
      }
    }
  }

  val chatItems = remember(state.messages) { buildChatItems(state.messages) }
  val listState = rememberLazyListState()
  var didInitialScroll by remember { mutableStateOf(false) }

  LaunchedEffect(chatItems.size) {
    if (chatItems.isNotEmpty()) {
      if (!didInitialScroll) {
        listState.scrollToItem(chatItems.lastIndex)
        didInitialScroll = true
      } else {
        listState.animateScrollToItem(chatItems.lastIndex)
      }
    }
  }

  Scaffold(
    modifier = Modifier
      .fillMaxSize()
      .imePadding(),
    containerColor = MaterialTheme.colorScheme.background,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      TopAppBar(
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.back),
            )
          }
        },
        title = {
          Row(verticalAlignment = Alignment.CenterVertically) {
            ConversationAvatar(
              name = state.displayName,
              address = state.address,
              size = 36.dp,
            )
            Spacer(Modifier.width(10.dp))
            Column {
              Text(
                text = state.displayName
                  ?: state.address.ifBlank { stringResource(R.string.sms_short) },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = if (state.displayName != null && state.address.isNotBlank()) {
                  state.address
                } else {
                  stringResource(R.string.sms_short)
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        },
        actions = {
          IconButton(
            onClick = {
              if (state.address.isNotBlank()) {
                runCatching {
                  context.startActivity(
                    Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", state.address, null)),
                  )
                }
              }
            },
          ) {
            Icon(
              imageVector = Icons.Rounded.Phone,
              contentDescription = stringResource(R.string.chat_call),
            )
          }
          Box {
            IconButton(onClick = { menuExpanded = true }) {
              Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = stringResource(R.string.more_options),
              )
            }
            DropdownMenu(
              expanded = menuExpanded,
              onDismissRequest = { menuExpanded = false },
            ) {
              DropdownMenuItem(
                text = { Text(stringResource(R.string.chat_copy_number)) },
                leadingIcon = {
                  Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                },
                onClick = {
                  menuExpanded = false
                  scope.launch {
                    clipboard.setClipEntry(
                      ClipEntry(ClipData.newPlainText("Subly", state.address)),
                    )
                    snackbarHostState.showSnackbar(copiedLabel)
                  }
                },
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.chat_delete)) },
                leadingIcon = {
                  Icon(Icons.Rounded.Delete, contentDescription = null)
                },
                onClick = {
                  menuExpanded = false
                  showDeleteDialog = true
                },
              )
            }
          }
        },
      )
    },
    bottomBar = {
      Composer(
        text = state.draft,
        onTextChange = viewModel::setDraft,
        sending = state.sending,
        onSend = {
          if (!isDefaultSms) {
            showRoleDialog = true
          } else {
            viewModel.send()
          }
        },
      )
    },
  ) { innerPadding ->
    when {
      state.loading -> Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
        contentAlignment = Alignment.Center,
      ) {
        CircularProgressIndicator()
      }

      state.messages.isEmpty() -> Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
        contentAlignment = Alignment.Center,
      ) {
        EmptyState(
          icon = Icons.Rounded.ChatBubble,
          title = stringResource(R.string.conversation_empty_title),
          body = stringResource(
            R.string.conversation_empty_body,
            state.displayName ?: state.address,
          ),
        )
      }

      else -> LazyColumn(
        state = listState,
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        items(
          items = chatItems,
          key = { item ->
            when (item) {
              is ChatItem.Day -> "day-${item.date}"
              is ChatItem.Msg -> "msg-${item.message.id}"
            }
          },
        ) { item ->
          when (item) {
            is ChatItem.Day -> DayHeader(
              date = item.date,
              modifier = Modifier.animateItem(),
            )
            is ChatItem.Msg -> MessageBubble(
              message = item.message,
              modifier = Modifier.animateItem(),
              onCopy = {
                scope.launch {
                  clipboard.setClipEntry(
                    ClipEntry(ClipData.newPlainText("Subly", item.message.body)),
                  )
                  snackbarHostState.showSnackbar(copiedLabel)
                }
              },
            )
          }
        }
      }
    }
  }

  if (showRoleDialog) {
    AlertDialog(
      onDismissRequest = { showRoleDialog = false },
      icon = { Icon(Icons.Rounded.Shield, contentDescription = null) },
      title = { Text(stringResource(R.string.role_needed_title)) },
      text = { Text(stringResource(R.string.role_needed_body)) },
      confirmButton = {
        TextButton(
          onClick = {
            showRoleDialog = false
            onRequestDefaultSms()
          },
        ) {
          Text(stringResource(R.string.role_needed_cta))
        }
      },
      dismissButton = {
        TextButton(onClick = { showRoleDialog = false }) {
          Text(stringResource(R.string.not_now))
        }
      },
    )
  }

  if (showDeleteDialog) {
    AlertDialog(
      onDismissRequest = { showDeleteDialog = false },
      title = { Text(stringResource(R.string.chat_delete_title)) },
      text = { Text(stringResource(R.string.chat_delete_body)) },
      confirmButton = {
        TextButton(
          onClick = {
            showDeleteDialog = false
            viewModel.deleteConversation()
          },
        ) {
          Text(
            text = stringResource(R.string.delete),
            color = MaterialTheme.colorScheme.error,
          )
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteDialog = false }) {
          Text(stringResource(R.string.cancel))
        }
      },
    )
  }
}

@Composable
private fun Composer(
  text: String,
  onTextChange: (String) -> Unit,
  sending: Boolean,
  onSend: () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    tonalElevation = 2.dp,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
      Row(verticalAlignment = Alignment.Bottom) {
        TextField(
          value = text,
          onValueChange = onTextChange,
          modifier = Modifier.weight(1f),
          placeholder = { Text(stringResource(R.string.message_hint)) },
          maxLines = 5,
          shape = RoundedCornerShape(26.dp),
          colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
          ),
        )
        Spacer(Modifier.width(8.dp))
        FilledIconButton(
          onClick = onSend,
          enabled = text.isNotBlank() && !sending,
          modifier = Modifier.size(54.dp),
        ) {
          if (sending) {
            CircularProgressIndicator(
              modifier = Modifier.size(22.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onPrimary,
            )
          } else {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.Send,
              contentDescription = stringResource(R.string.send),
            )
          }
        }
      }
      AnimatedVisibility(
        visible = text.isNotEmpty(),
        enter = fadeIn(tween(180)) + expandVertically(tween(200)),
        exit = fadeOut(tween(140)) + shrinkVertically(tween(180)),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 5.dp, start = 8.dp, end = 8.dp),
          horizontalArrangement = Arrangement.End,
        ) {
          Text(
            text = pluralStringResource(R.plurals.char_count, text.length, text.length),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = " · ",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = stringResource(R.string.sms_count, SmsCounter.parts(text)),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
private fun DayHeader(
  date: Long,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(vertical = 10.dp),
    horizontalArrangement = Arrangement.Center,
  ) {
    Surface(
      shape = CircleShape,
      color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
      Text(
        text = TimeFormat.dayLabel(date),
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun MessageBubble(
  message: Message,
  onCopy: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
    val outgoing = message.isOutgoing
    val bubbleColor = when {
      message.isFailed -> MaterialTheme.colorScheme.errorContainer
      outgoing -> MaterialTheme.colorScheme.primaryContainer
      else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = when {
      message.isFailed -> MaterialTheme.colorScheme.onErrorContainer
      outgoing -> MaterialTheme.colorScheme.onPrimaryContainer
      else -> MaterialTheme.colorScheme.onSurface
    }
    val shape = if (outgoing) {
      RoundedCornerShape(
        topStart = 24.dp,
        topEnd = 24.dp,
        bottomStart = 24.dp,
        bottomEnd = 8.dp,
      )
    } else {
      RoundedCornerShape(
        topStart = 24.dp,
        topEnd = 24.dp,
        bottomStart = 8.dp,
        bottomEnd = 24.dp,
      )
    }

    Column(
      modifier = Modifier
        .widthIn(max = maxWidth * 0.82f)
        .align(if (outgoing) Alignment.CenterEnd else Alignment.CenterStart)
        .clip(shape)
        .background(bubbleColor)
        .combinedClickable(onClick = {}, onLongClick = onCopy)
        .padding(start = 15.dp, end = 15.dp, top = 10.dp, bottom = 8.dp),
    ) {
      Text(
        text = message.body,
        style = MaterialTheme.typography.bodyLarge,
        color = contentColor,
      )
      Spacer(Modifier.height(3.dp))
      Row(
        modifier = Modifier.align(Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = TimeFormat.clock(message.date),
          style = MaterialTheme.typography.labelSmall,
          color = contentColor.copy(alpha = 0.65f),
        )
        if (outgoing) {
          Spacer(Modifier.width(4.dp))
          Icon(
            imageVector = when {
              message.isFailed -> Icons.Rounded.Error
              message.isPending -> Icons.Rounded.Schedule
              else -> Icons.Rounded.Check
            },
            contentDescription = when {
              message.isFailed -> stringResource(R.string.status_failed)
              message.isPending -> stringResource(R.string.status_pending)
              else -> stringResource(R.string.status_sent)
            },
            tint = if (message.isFailed) {
              MaterialTheme.colorScheme.error
            } else {
              contentColor.copy(alpha = 0.65f)
            },
            modifier = Modifier.size(14.dp),
          )
        }
      }
    }
  }
}

private sealed interface ChatItem {
  data class Day(val date: Long) : ChatItem
  data class Msg(val message: Message) : ChatItem
}

private fun buildChatItems(messages: List<Message>): List<ChatItem> {
  val items = mutableListOf<ChatItem>()
  var lastDay: LocalDate? = null
  val zone = ZoneId.systemDefault()

  messages.forEach { message ->
    val day = Instant.ofEpochMilli(message.date).atZone(zone).toLocalDate()
    if (day != lastDay) {
      items += ChatItem.Day(message.date)
      lastDay = day
    }
    items += ChatItem.Msg(message)
  }
  return items
}
