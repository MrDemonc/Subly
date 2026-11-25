package com.demonlab.subly.ui.newmessage

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.demonlab.subly.R
import com.demonlab.subly.data.ContactSuggestion
import com.demonlab.subly.data.SmsRepository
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
  var address by rememberSaveable { mutableStateOf(initialAddress) }
  var body by rememberSaveable { mutableStateOf(initialBody) }
  var sending by remember { mutableStateOf(false) }
  var showRoleDialog by remember { mutableStateOf(false) }
  var showContactPicker by remember { mutableStateOf(false) }

  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  val invalidRecipient = stringResource(R.string.invalid_recipient)
  val sendFailed = stringResource(R.string.send_failed)

  fun performSend() {
    val recipient = address.trim()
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

  Scaffold(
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
        title = { Text(stringResource(R.string.new_message_title)) },
      )
    },
    bottomBar = {
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 2.dp,
      ) {
        Button(
          onClick = ::performSend,
          enabled = address.isNotBlank() && body.isNotBlank() && !sending,
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .height(54.dp),
          shape = RoundedCornerShape(20.dp),
        ) {
          if (sending) {
            CircularProgressIndicator(
              modifier = Modifier.size(20.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onPrimary,
            )
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.sending))
          } else {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.Send,
              contentDescription = null,
              modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.send))
          }
        }
      }
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(innerPadding)
        .verticalScroll(rememberScrollState())
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      OutlinedTextField(
        value = address,
        onValueChange = { address = it },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.recipient_label)) },
        placeholder = { Text(stringResource(R.string.recipient_hint)) },
        leadingIcon = {
          Icon(Icons.Rounded.Person, contentDescription = null)
        },
        trailingIcon = {
          IconButton(onClick = { showContactPicker = true }) {
            Icon(
              imageVector = Icons.Rounded.Contacts,
              contentDescription = stringResource(R.string.pick_contact),
            )
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(22.dp),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
      )

      OutlinedTextField(
        value = body,
        onValueChange = { body = it },
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 160.dp),
        label = { Text(stringResource(R.string.message_label)) },
        placeholder = { Text(stringResource(R.string.message_hint)) },
        minLines = 5,
        maxLines = 12,
        shape = RoundedCornerShape(22.dp),
      )

      if (body.isNotEmpty()) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
        ) {
          Text(
            text = pluralStringResource(R.plurals.char_count, body.length, body.length),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = " · ",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = stringResource(R.string.sms_count, SmsCounter.parts(body)),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }

  if (showContactPicker) {
    ContactPickerDialog(
      repository = repository,
      contactsGranted = contactsGranted,
      onRequestContacts = onRequestContacts,
      onDismiss = { showContactPicker = false },
      onPick = { contact ->
        address = contact.number
        showContactPicker = false
      },
    )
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
private fun ContactPickerDialog(
  repository: SmsRepository,
  contactsGranted: Boolean,
  onRequestContacts: () -> Unit,
  onDismiss: () -> Unit,
  onPick: (ContactSuggestion) -> Unit,
) {
  var query by rememberSaveable { mutableStateOf("") }
  var results by remember { mutableStateOf<List<ContactSuggestion>>(emptyList()) }
  var searching by remember { mutableStateOf(false) }

  LaunchedEffect(query, contactsGranted) {
    if (!contactsGranted) {
      results = emptyList()
      searching = false
      return@LaunchedEffect
    }
    if (query.isBlank()) {
      results = emptyList()
      searching = false
      return@LaunchedEffect
    }
    searching = true
    delay(250)
    results = repository.searchContacts(query)
    searching = false
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .widthIn(max = 560.dp),
      shape = MaterialTheme.shapes.extraLarge,
      color = MaterialTheme.colorScheme.surfaceContainerHigh,
      tonalElevation = 6.dp,
    ) {
      Column(modifier = Modifier.padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = stringResource(R.string.contact_picker_title),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
          )
          IconButton(onClick = onDismiss) {
            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.close))
          }
        }

        if (!contactsGranted) {
          Text(
            text = stringResource(R.string.contacts_permission_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(Modifier.height(12.dp))
          Button(onClick = onRequestContacts) {
            Text(stringResource(R.string.allow_contacts))
          }
        } else {
          OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.contact_search_hint)) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(20.dp),
          )
          Spacer(Modifier.height(12.dp))
          when {
            searching -> Box(
              modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
              contentAlignment = Alignment.Center,
            ) {
              CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            }

            query.isNotBlank() && results.isEmpty() -> Text(
              text = stringResource(R.string.no_contacts_found),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(vertical = 16.dp),
            )

            else -> LazyColumn(
              modifier = Modifier.heightIn(max = 340.dp),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              items(results, key = { it.number }) { contact ->
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onPick(contact) }
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                  )
                  Spacer(Modifier.width(12.dp))
                  Column(Modifier.weight(1f)) {
                    Text(
                      text = contact.name,
                      style = MaterialTheme.typography.titleSmall,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = contact.number,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
