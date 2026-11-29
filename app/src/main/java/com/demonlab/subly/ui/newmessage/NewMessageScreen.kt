package com.demonlab.subly.ui.newmessage

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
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
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.demonlab.subly.R
import com.demonlab.subly.data.ContactSuggestion
import com.demonlab.subly.data.SmsRepository
import com.demonlab.subly.ui.components.ConversationAvatar
import com.demonlab.subly.ui.components.EmptyState
import com.demonlab.subly.ui.components.SectionHeader
import com.demonlab.subly.util.SmsCounter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewMessageScreen(
  repository: SmsRepository,
  initialAddress: String,
  initialBody: String,
  isDefaultSms: Boolean,
  contactsGranted: Boolean,
  onRequestContacts: () -> Unit,
  onRequestDefaultSms: () -> Unit,
  onSent: (threadId: Long, address: String) -> Unit,
  onBack: () -> Unit,
) {
  var recipientQuery by rememberSaveable { mutableStateOf(initialAddress) }
  var selectedNumber by rememberSaveable { mutableStateOf(initialAddress.trim()) }
  var selectedName by rememberSaveable { mutableStateOf<String?>(null) }
  var selectedLabel by rememberSaveable { mutableStateOf<String?>(null) }
  var isRecipientLocked by rememberSaveable { mutableStateOf(initialAddress.isNotBlank()) }
  var dialpadMode by rememberSaveable { mutableStateOf(false) }

  var body by rememberSaveable { mutableStateOf(initialBody) }
  var sending by remember { mutableStateOf(false) }
  var showRoleDialog by remember { mutableStateOf(false) }

  var allContacts by remember { mutableStateOf<List<ContactSuggestion>>(emptyList()) }
  var remoteMatches by remember { mutableStateOf<List<ContactSuggestion>>(emptyList()) }
  var loadingContacts by remember { mutableStateOf(false) }

  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  val keyboardController = LocalSoftwareKeyboardController.current
  val recipientFocusRequester = remember { FocusRequester() }
  val messageFocusRequester = remember { FocusRequester() }

  val invalidRecipient = stringResource(R.string.invalid_recipient)
  val sendFailed = stringResource(R.string.send_failed)

  LaunchedEffect(initialAddress, contactsGranted) {
    if (initialAddress.isNotBlank() && contactsGranted && selectedName == null) {
      selectedName = repository.displayName(initialAddress)
    }
  }

  LaunchedEffect(Unit) {
    delay(220)
    if (isRecipientLocked) {
      messageFocusRequester.requestFocus()
    } else {
      recipientFocusRequester.requestFocus()
    }
  }

  LaunchedEffect(contactsGranted) {
    if (!contactsGranted) {
      allContacts = emptyList()
      loadingContacts = false
      return@LaunchedEffect
    }
    loadingContacts = true
    allContacts = repository.loadContacts(limit = 200)
    loadingContacts = false
  }

  LaunchedEffect(recipientQuery, contactsGranted, isRecipientLocked) {
    if (!contactsGranted || isRecipientLocked || recipientQuery.isBlank()) {
      remoteMatches = emptyList()
      return@LaunchedEffect
    }
    delay(150)
    remoteMatches = repository.searchContacts(recipientQuery)
  }

  val displayedContacts = remember(allContacts, remoteMatches, recipientQuery) {
    filterAndMergeContacts(
      allContacts = allContacts,
      remoteMatches = remoteMatches,
      query = recipientQuery,
    )
  }

  val effectiveRecipient = remember(isRecipientLocked, selectedNumber, recipientQuery) {
    if (isRecipientLocked) selectedNumber.trim() else recipientQuery.trim()
  }

  fun selectContact(contact: ContactSuggestion) {
    selectedNumber = contact.number
    selectedName = contact.name.takeIf { it != contact.number }
    selectedLabel = contact.label
    recipientQuery = contact.number
    isRecipientLocked = true
    scope.launch {
      delay(80)
      messageFocusRequester.requestFocus()
    }
  }

  fun selectDirectNumber(rawNumber: String) {
    val clean = rawNumber.trim()
    if (clean.isEmpty()) return
    selectedNumber = clean
    selectedName = null
    selectedLabel = null
    recipientQuery = clean
    isRecipientLocked = true
    scope.launch {
      delay(80)
      messageFocusRequester.requestFocus()
    }
  }

  fun clearSelectedRecipient() {
    isRecipientLocked = false
    selectedNumber = ""
    selectedName = null
    selectedLabel = null
    recipientQuery = ""
    scope.launch {
      delay(80)
      recipientFocusRequester.requestFocus()
    }
  }

  fun performSend() {
    val recipient = effectiveRecipient
    if (recipient.isEmpty()) {
      scope.launch { snackbarHostState.showSnackbar(invalidRecipient) }
      return
    }
    if (!isDefaultSms) {
      showRoleDialog = true
      return
    }
    if (body.isBlank() || sending) return

    sending = true
    scope.launch {
      repository.sendMessage(recipient, body)
        .onSuccess {
          sending = false
          val threadId = runCatching {
            repository.getOrCreateThreadId(recipient)
          }.getOrDefault(0L)
          onSent(threadId, recipient)
        }
        .onFailure {
          sending = false
          snackbarHostState.showSnackbar(sendFailed)
        }
    }
  }

  val emphasizedDecelerate = remember { CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f) }

  Scaffold(
    modifier = Modifier
      .fillMaxSize()
      .imePadding(),
    containerColor = MaterialTheme.colorScheme.background,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      TopAppBar(
        navigationIcon = {
          FilledTonalIconButton(
            onClick = {
              keyboardController?.hide()
              onBack()
            },
            modifier = Modifier.padding(start = 6.dp),
            shape = CircleShape,
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.back),
            )
          }
        },
        title = {
          Text(
            text = stringResource(R.string.new_message_title),
            fontWeight = FontWeight.SemiBold,
          )
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.background,
        ),
      )
    },
    bottomBar = {
      NewMessageComposer(
        text = body,
        onTextChange = { body = it },
        canSend = effectiveRecipient.isNotEmpty() && body.isNotBlank(),
        sending = sending,
        focusRequester = messageFocusRequester,
        onSend = ::performSend,
      )
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    ) {
      AnimatedContent(
        targetState = isRecipientLocked,
        transitionSpec = {
          (fadeIn(tween(220, easing = emphasizedDecelerate)) +
            expandVertically(tween(240, easing = emphasizedDecelerate)))
            .togetherWith(
              fadeOut(tween(160)) + shrinkVertically(tween(200)),
            )
        },
        label = "recipientHeader",
      ) { locked ->
        if (locked) {
          SelectedRecipientCard(
            name = selectedName,
            number = selectedNumber,
            label = selectedLabel,
            onClear = ::clearSelectedRecipient,
          )
        } else {
          RecipientSearchBar(
            query = recipientQuery,
            dialpadMode = dialpadMode,
            focusRequester = recipientFocusRequester,
            onQueryChange = { recipientQuery = it },
            onToggleKeyboard = {
              dialpadMode = !dialpadMode
              recipientFocusRequester.requestFocus()
            },
            onSubmit = {
              val clean = recipientQuery.trim()
              if (clean.isNotEmpty()) {
                val exact = displayedContacts.firstOrNull {
                  normalizeDigits(it.number) == normalizeDigits(clean)
                }
                if (exact != null) {
                  selectContact(exact)
                } else {
                  selectDirectNumber(clean)
                }
              }
            },
          )
        }
      }

      AnimatedContent(
        targetState = isRecipientLocked,
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f),
        transitionSpec = {
          (fadeIn(tween(240, easing = emphasizedDecelerate)) +
            scaleIn(tween(240, easing = emphasizedDecelerate), initialScale = 0.97f))
            .togetherWith(
              fadeOut(tween(160)) + scaleOut(tween(160), targetScale = 0.97f),
            )
        },
        label = "recipientContent",
      ) { locked ->
        if (locked) {
          ReadyToComposePrompt(
            recipientLabel = selectedName?.takeIf { it.isNotBlank() } ?: selectedNumber,
          )
        } else {
          ContactsListArea(
            query = recipientQuery,
            contacts = displayedContacts,
            loading = loadingContacts,
            contactsGranted = contactsGranted,
            onRequestContacts = onRequestContacts,
            onPickContact = ::selectContact,
            onPickDirectNumber = ::selectDirectNumber,
          )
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
}

@Composable
private fun RecipientSearchBar(
  query: String,
  dialpadMode: Boolean,
  focusRequester: FocusRequester,
  onQueryChange: (String) -> Unit,
  onToggleKeyboard: () -> Unit,
  onSubmit: () -> Unit,
) {
  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp, vertical = 6.dp),
    shape = RoundedCornerShape(26.dp),
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = stringResource(R.string.recipient_label),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
      )
      TextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
          .weight(1f)
          .focusRequester(focusRequester),
        singleLine = true,
        placeholder = {
          Text(
            text = stringResource(R.string.recipient_search_hint),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
        keyboardOptions = KeyboardOptions(
          keyboardType = if (dialpadMode) KeyboardType.Phone else KeyboardType.Text,
          imeAction = ImeAction.Next,
        ),
        keyboardActions = KeyboardActions(onNext = { onSubmit() }, onDone = { onSubmit() }),
        colors = TextFieldDefaults.colors(
          focusedContainerColor = Color.Transparent,
          unfocusedContainerColor = Color.Transparent,
          focusedIndicatorColor = Color.Transparent,
          unfocusedIndicatorColor = Color.Transparent,
        ),
      )
      if (query.isNotEmpty()) {
        IconButton(onClick = { onQueryChange("") }) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = stringResource(R.string.close),
          )
        }
      }
      FilledTonalIconButton(
        onClick = onToggleKeyboard,
        shape = CircleShape,
      ) {
        Icon(
          imageVector = if (dialpadMode) Icons.Rounded.Keyboard else Icons.Rounded.Dialpad,
          contentDescription = stringResource(
            if (dialpadMode) R.string.switch_to_text_keyboard else R.string.switch_to_dialpad,
          ),
        )
      }
    }
  }
}

@Composable
private fun SelectedRecipientCard(
  name: String?,
  number: String,
  label: String?,
  onClear: () -> Unit,
) {
  Surface(
    onClick = onClear,
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp, vertical = 6.dp),
    shape = RoundedCornerShape(24.dp),
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      ConversationAvatar(
        name = name,
        address = number,
        size = 42.dp,
      )
      Spacer(Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = name?.takeIf { it.isNotBlank() } ?: number,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        val subtitle = buildList {
          if (!name.isNullOrBlank()) add(number)
          if (!label.isNullOrBlank()) add(label)
        }.joinToString(" · ")
        if (subtitle.isNotEmpty()) {
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      FilledTonalIconButton(
        onClick = onClear,
        shape = CircleShape,
      ) {
        Icon(
          imageVector = Icons.Rounded.Close,
          contentDescription = stringResource(R.string.change_recipient),
        )
      }
    }
  }
}

@Composable
private fun ContactsListArea(
  query: String,
  contacts: List<ContactSuggestion>,
  loading: Boolean,
  contactsGranted: Boolean,
  onRequestContacts: () -> Unit,
  onPickContact: (ContactSuggestion) -> Unit,
  onPickDirectNumber: (String) -> Unit,
) {
  val trimmedQuery = query.trim()
  val showDirectNumberCard = trimmedQuery.any { it.isDigit() } &&
    contacts.none { normalizeDigits(it.number) == normalizeDigits(trimmedQuery) }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 16.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    if (showDirectNumberCard) {
      item(key = "direct_number") {
        DirectNumberCard(
          number = trimmedQuery,
          onClick = { onPickDirectNumber(trimmedQuery) },
          modifier = Modifier.animateItem(),
        )
      }
    }

    if (!contactsGranted) {
      item(key = "contacts_permission") {
        ContactsPermissionCard(
          onRequestContacts = onRequestContacts,
          modifier = Modifier.padding(top = 6.dp),
        )
      }
      return@LazyColumn
    }

    if (loading && contacts.isEmpty()) {
      item(key = "loading") {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
          contentAlignment = Alignment.Center,
        ) {
          CircularProgressIndicator(strokeWidth = 2.5.dp)
        }
      }
      return@LazyColumn
    }

    if (contacts.isEmpty()) {
      if (!showDirectNumberCard) {
        item(key = "empty") {
          EmptyState(
            icon = if (trimmedQuery.isEmpty()) Icons.Rounded.Contacts else Icons.Rounded.PersonSearch,
            title = stringResource(
              if (trimmedQuery.isEmpty()) R.string.contacts_empty else R.string.no_contacts_found,
            ),
            body = stringResource(
              if (trimmedQuery.isEmpty()) R.string.recipient_search_hint else R.string.no_results_body,
            ),
            modifier = Modifier.padding(top = 20.dp),
          )
        }
      }
      return@LazyColumn
    }

    if (trimmedQuery.isEmpty()) {
      val starred = contacts.filter { it.starred }
      val regular = contacts.filterNot { it.starred }

      if (starred.isNotEmpty()) {
        item(key = "header_starred") {
          SectionHeader(
            title = stringResource(R.string.contacts_starred),
            modifier = Modifier.padding(horizontal = 6.dp),
          )
        }
        items(
          items = starred,
          key = { "star-${it.number}" },
        ) { contact ->
          ContactRow(
            contact = contact,
            onClick = { onPickContact(contact) },
            modifier = Modifier.animateItem(),
          )
        }
      }

      if (regular.isNotEmpty()) {
        item(key = "header_all") {
          SectionHeader(
            title = stringResource(R.string.contacts_all),
            modifier = Modifier.padding(
              start = 6.dp,
              end = 6.dp,
              top = if (starred.isNotEmpty()) 8.dp else 0.dp,
            ),
          )
        }
        items(
          items = regular,
          key = { "all-${it.number}" },
        ) { contact ->
          ContactRow(
            contact = contact,
            onClick = { onPickContact(contact) },
            modifier = Modifier.animateItem(),
          )
        }
      }
    } else {
      items(
        items = contacts,
        key = { "search-${it.number}" },
      ) { contact ->
        ContactRow(
          contact = contact,
          onClick = { onPickContact(contact) },
          modifier = Modifier.animateItem(),
        )
      }
    }
  }
}

@Composable
private fun DirectNumberCard(
  number: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    modifier = modifier
      .fillMaxWidth()
      .padding(bottom = 4.dp),
    shape = RoundedCornerShape(22.dp),
    color = MaterialTheme.colorScheme.primaryContainer,
    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .size(44.dp)
          .clip(CircleShape)
          .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.Dialpad,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onPrimary,
          modifier = Modifier.size(20.dp),
        )
      }
      Spacer(Modifier.width(14.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = stringResource(R.string.send_to_number, number),
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = stringResource(R.string.tap_to_use_number),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
        )
      }
    }
  }
}

@Composable
private fun ContactsPermissionCard(
  onRequestContacts: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(26.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
  ) {
    Column(
      modifier = Modifier.padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
          modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.secondaryContainer),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.Contacts,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
          )
        }
        Spacer(Modifier.width(12.dp))
        Text(
          text = stringResource(R.string.contacts_permission_title),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
      }
      Text(
        text = stringResource(R.string.contacts_permission_body),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Button(
        onClick = onRequestContacts,
        shape = RoundedCornerShape(20.dp),
      ) {
        Text(stringResource(R.string.allow_contacts))
      }
    }
  }
}

@Composable
private fun ContactRow(
  contact: ContactSuggestion,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(22.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      ConversationAvatar(
        name = contact.name,
        address = contact.number,
        size = 44.dp,
      )
      Spacer(Modifier.width(14.dp))
      Column(modifier = Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = contact.name,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          if (contact.starred) {
            Spacer(Modifier.width(6.dp))
            Icon(
              imageVector = Icons.Rounded.Star,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(15.dp),
            )
          }
        }
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = contact.number,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (!contact.label.isNullOrBlank()) {
            Text(
              text = " · ${contact.label}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
              maxLines = 1,
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ReadyToComposePrompt(
  recipientLabel: String,
) {
  val shape = MaterialShapes.Cookie9Sided.toShape()
  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = 32.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Box(
      modifier = Modifier
        .size(92.dp)
        .clip(shape)
        .background(MaterialTheme.colorScheme.primaryContainer),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Rounded.ChatBubble,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.size(38.dp),
      )
    }
    Spacer(Modifier.height(18.dp))
    Text(
      text = stringResource(R.string.new_message_ready_title),
      style = MaterialTheme.typography.titleLarge,
      fontWeight = FontWeight.Bold,
      textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(6.dp))
    Text(
      text = stringResource(R.string.new_message_ready_body, recipientLabel),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
private fun NewMessageComposer(
  text: String,
  onTextChange: (String) -> Unit,
  canSend: Boolean,
  sending: Boolean,
  focusRequester: FocusRequester,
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
          modifier = Modifier
            .weight(1f)
            .focusRequester(focusRequester),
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
          enabled = canSend && !sending,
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

private fun filterAndMergeContacts(
  allContacts: List<ContactSuggestion>,
  remoteMatches: List<ContactSuggestion>,
  query: String,
): List<ContactSuggestion> {
  val term = query.trim()
  if (term.isEmpty()) return allContacts

  val digitTerm = normalizeDigits(term)
  val localMatches = allContacts.filter { contact ->
    contact.name.contains(term, ignoreCase = true) ||
      contact.number.contains(term, ignoreCase = true) ||
      (digitTerm.isNotEmpty() && normalizeDigits(contact.number).contains(digitTerm))
  }

  if (remoteMatches.isEmpty()) return localMatches

  val merged = LinkedHashMap<String, ContactSuggestion>()
  localMatches.forEach { merged.putIfAbsent(normalizeDigits(it.number).ifEmpty { it.number }, it) }
  remoteMatches.forEach { merged.putIfAbsent(normalizeDigits(it.number).ifEmpty { it.number }, it) }
  return merged.values.toList()
}

private fun normalizeDigits(value: String): String =
  value.filter { it.isDigit() || it == '+' }
